package com.hienthai.fastowin.server

import com.hienthai.fastowin.localization.TextKey
import com.hienthai.fastowin.protocol.AuthSessionResponse
import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.ProtocolGameMode
import com.hienthai.fastowin.protocol.ProtocolJson
import com.hienthai.fastowin.protocol.ServerMessage
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** #221: a full server asks newcomers to wait while players holding a room or a seat get back in. */
class PlayerAdmissionTest {
    @Test
    fun `cap admits below the limit, refuses newcomers at it and always admits returning players`() {
        val limiter = PlayerAdmissionLimiter(maxPlayers = 2)
        assertTrue(limiter.admits(connectedPlayers = 1, returningPlayer = false))
        assertFalse(limiter.admits(connectedPlayers = 2, returningPlayer = false))
        assertTrue(limiter.admits(connectedPlayers = 5, returningPlayer = true))
        assertTrue(limiter.renderMetrics(connectedPlayers = 2).contains("fasttowin_admission_busy_rejected_total 1"))
        assertTrue(PlayerAdmissionLimiter(maxPlayers = 0).admits(connectedPlayers = 10_000, returningPlayer = false))
    }

    @Test
    fun `cap comes from the environment and is off by default`() {
        assertEquals(0, PlayerAdmissionLimiter.fromEnvironment(emptyMap()).maxPlayers)
        assertEquals(1_500, PlayerAdmissionLimiter.fromEnvironment(mapOf("FASTTOWIN_ADMISSION_MAX_PLAYERS" to " 1500 ")).maxPlayers)
        assertFailsWith<IllegalArgumentException> { PlayerAdmissionLimiter.fromEnvironment(mapOf("FASTTOWIN_ADMISSION_MAX_PLAYERS" to "many")) }
        assertFailsWith<IllegalArgumentException> { PlayerAdmissionLimiter.fromEnvironment(mapOf("FASTTOWIN_ADMISSION_MAX_PLAYERS" to "-1")) }
    }

    @Test
    fun `a newcomer to a full server is told to wait and the socket closes with try-again-later`() = testApplication {
        application { gameModule(admissionLimiter = PlayerAdmissionLimiter(maxPlayers = 1)) }
        val client = createClient { install(WebSockets) }
        val first = client.webSocketSession("/game")
        val newcomer = client.webSocketSession("/game")
        try {
            first.sendMessage(ClientMessage.ConnectGuest("First player"))
            first.receiveMessage<ServerMessage.SessionReady>()

            newcomer.sendMessage(ClientMessage.ConnectGuest("Newcomer"))
            val busy = newcomer.receiveMessage<ServerMessage.Error>()
            assertEquals("SERVER_BUSY", busy.code)
            assertEquals(TextKey.ServerBusy.name, busy.messageKey)
            val closed = withTimeout(5_000) { newcomer.closeReason.await() }
            assertEquals(CloseReason.Codes.TRY_AGAIN_LATER.code, closed?.code)
            assertEquals(SERVER_BUSY_CLOSE_REASON, closed?.message)
        } finally {
            first.close()
            newcomer.close()
        }
    }

    @Test
    fun `a player whose old socket still holds their seat gets back in on a full server`() = testApplication {
        application { gameModule(admissionLimiter = PlayerAdmissionLimiter(maxPlayers = 1)) }
        val client = createClient { install(WebSockets) }
        val stale = client.webSocketSession("/game")
        val fresh = client.webSocketSession("/game")
        try {
            stale.sendMessage(ClientMessage.ConnectGuest("Flaky network"))
            val token = stale.receiveMessage<ServerMessage.SessionReady>().resumeToken

            fresh.sendMessage(ClientMessage.ConnectGuest("Flaky network", resumeToken = token))
            assertIs<ServerMessage.SessionReady>(fresh.receiveMessage<ServerMessage.SessionReady>())
        } finally {
            stale.close()
            fresh.close()
        }
    }

    @Test
    fun `a player in a match returns to a server that filled up while they were away`() = testApplication {
        val authService = AuthenticationService(InMemoryAuthRepository(), passwordHasher = PasswordHasher(iterations = 1_000))
        val host = authService.registerVerified("admission-host@example.com", "Host")
        val guest = authService.registerVerified("admission-guest@example.com", "Guest")
        application {
            gameModule(
                engine = GameEngine(playQuotaRepository = InMemoryPlayQuotaRepository()),
                authService = authService,
                admissionLimiter = PlayerAdmissionLimiter(maxPlayers = 2)
            )
        }
        val client = createClient { install(WebSockets) }
        val hostSocket = client.webSocketSession("/game")
        val guestSocket = client.webSocketSession("/game")
        val newcomer = client.webSocketSession("/game")
        val lateNewcomer = client.webSocketSession("/game")
        val hostReturn = client.webSocketSession("/game")
        try {
            hostSocket.sendMessage(ClientMessage.ConnectAccount(host.accessToken))
            val hostToken = hostSocket.receiveMessage<ServerMessage.SessionReady>().resumeToken
            guestSocket.sendMessage(ClientMessage.ConnectAccount(guest.accessToken))
            guestSocket.receiveMessage<ServerMessage.SessionReady>()

            hostSocket.sendMessage(ClientMessage.CreateRoom("Admission room", "123456", ProtocolGameMode.ORDER))
            val room = hostSocket.receiveMessage<ServerMessage.RoomCreated>().game
            guestSocket.sendMessage(ClientMessage.JoinRoom(room.roomId, "123456"))
            hostSocket.receiveMessage<ServerMessage.RoomUpdated>()
            guestSocket.receiveMessage<ServerMessage.RoomUpdated>()
            hostSocket.sendMessage(ClientMessage.SetReady(room.roomId, true))
            guestSocket.receiveMessage<ServerMessage.RoomUpdated>()
            guestSocket.sendMessage(ClientMessage.SetReady(room.roomId, true))
            guestSocket.receiveMessage<ServerMessage.GameStarted>()

            // The host drops; a newcomer takes the free slot and the server is full again.
            hostSocket.close()
            delay(500) // let the server release the host's session
            newcomer.sendMessage(ClientMessage.ConnectGuest("Newcomer"))
            newcomer.receiveMessage<ServerMessage.SessionReady>()
            lateNewcomer.sendMessage(ClientMessage.ConnectGuest("Late newcomer"))
            assertEquals("SERVER_BUSY", lateNewcomer.receiveMessage<ServerMessage.Error>().code)

            hostReturn.sendMessage(ClientMessage.ConnectAccount(host.accessToken, resumeToken = hostToken))
            val ready = hostReturn.receiveMessage<ServerMessage.SessionReady>()
            assertEquals(room.roomId, ready.currentGame?.roomId)
        } finally {
            listOf(guestSocket, newcomer, lateNewcomer, hostReturn).forEach { it.close() }
        }
    }

    private suspend fun AuthenticationService.registerVerified(email: String, displayName: String): AuthSessionResponse {
        val session = assertIs<AuthResult.Success>(register(email, "strong-password-123", displayName, "android")).session
        val verification = assertIs<AccountActionResult.Success>(requestEmailVerification(session.accessToken))
        assertIs<AccountActionResult.Success>(
            confirmEmailVerification(session.accessToken, requireNotNull(verification.emailVerificationCode))
        )
        return session
    }

    private suspend fun DefaultClientWebSocketSession.sendMessage(message: ClientMessage) {
        send(Frame.Text(ProtocolJson.encodeToString<ClientMessage>(message)))
    }

    private suspend inline fun <reified T : ServerMessage> DefaultClientWebSocketSession.receiveMessage(): T = withTimeout(5_000) {
        while (true) {
            val frame = incoming.receive() as? Frame.Text ?: continue
            val message = ProtocolJson.decodeFromString<ServerMessage>(frame.readText())
            if (message is T) return@withTimeout message
        }
        @Suppress("UNREACHABLE_CODE") error("unreachable")
    }
}
