package com.hienthai.fastowin.server

import com.hienthai.fastowin.protocol.ClientMessage
import com.hienthai.fastowin.protocol.ServerMessage
import com.hienthai.fastowin.protocol.ProtocolJson
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Guest play was retired: production refuses new guests, while existing guests can still resume. */
class GuestSignupClosedTest {
    @Test
    fun `closed signup refuses a new guest but resumes an existing one`() = runTest {
        val repository = InMemoryGuestIdentityRepository()
        val existing = GameEngine(identityRepository = repository).connectGuest("Khách cũ", null)

        val closed = GameEngine(identityRepository = repository, guestSignupEnabled = false)
        assertFailsWith<GuestSignupClosedException> { closed.connectGuest("Khách mới", null) }

        val resumed = closed.connectGuest("Khách cũ", existing.resumeToken)
        assertEquals(existing.playerId, resumed.playerId)
    }

    @Test
    fun `production closes guest signup unless explicitly configured`() {
        assertFalse(guestSignupEnabled("prod", null))
        assertTrue(guestSignupEnabled("dev", null))
        assertTrue(guestSignupEnabled("prod", " TRUE "))
        assertFalse(guestSignupEnabled("dev", "false"))
        // An unreadable value falls back to the environment default instead of opening signup.
        assertFalse(guestSignupEnabled("prod", "yes"))
    }

    @Test
    fun `websocket tells an old guest client that signup is closed`() = testApplication {
        application { gameModule(engine = GameEngine(guestSignupEnabled = false)) }
        val socket = createClient { install(WebSockets) }.webSocketSession("/game")
        try {
            socket.sendMessage(ClientMessage.ConnectGuest("Old app guest"))
            assertEquals("GUEST_SIGNUP_CLOSED", socket.receiveMessage<ServerMessage.Error>().code)
        } finally {
            socket.close()
        }
    }

    private suspend fun DefaultClientWebSocketSession.sendMessage(message: ClientMessage) {
        send(Frame.Text(ProtocolJson.encodeToString<ClientMessage>(message)))
    }

    private suspend inline fun <reified T : ServerMessage> DefaultClientWebSocketSession.receiveMessage(): T {
        while (true) {
            val frame = incoming.receive() as? Frame.Text ?: continue
            val message = ProtocolJson.decodeFromString<ServerMessage>(frame.readText())
            if (message is T) return message
        }
    }
}
