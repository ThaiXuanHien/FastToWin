package com.hienthai.fastowin.localization

/** Kết bạn sau trận, lịch sử đấu và "Đối thủ gần đây" (#197). */
internal val friendsAfterMatchTexts: Map<AppLanguage, Map<TextKey, String>> = mapOf(
    AppLanguage.VIETNAMESE to mapOf(
        TextKey.FriendMutualAcceptedNotice to "{player} cũng đã mời bạn — hai bạn đã thành bạn bè!",
        TextKey.FriendRequestDailyLimitNotice to "Hôm nay bạn đã gửi đủ {limit} lời mời kết bạn. Thử lại sau 00:00.",
        TextKey.FriendBadgeAdd to "Kết bạn với {player}",
        TextKey.FriendBadgeSent to "Đã gửi lời mời kết bạn",
        TextKey.FriendBadgeAccept to "Chấp nhận lời mời kết bạn của {player}",
        TextKey.FriendBadgeFriends to "Đã là bạn bè – mở hồ sơ",
        TextKey.FriendStateAdd to "Kết bạn",
        TextKey.FriendStateSent to "Đã gửi",
        TextKey.FriendStateAccept to "Chấp nhận",
        TextKey.FriendStateFriends to "Bạn bè",
        TextKey.RecentOpponentsTitle to "Đối thủ gần đây",
        TextKey.RecentOpponentsMeta to "10 trận cuối",
        TextKey.RecentOpponentsMore to "Xem thêm",
    ),
    AppLanguage.ENGLISH to mapOf(
        TextKey.FriendMutualAcceptedNotice to "{player} had invited you too — you are now friends!",
        TextKey.FriendRequestDailyLimitNotice to "You have sent {limit} friend requests today. Try again after midnight.",
        TextKey.FriendBadgeAdd to "Add {player} as a friend",
        TextKey.FriendBadgeSent to "Friend request sent",
        TextKey.FriendBadgeAccept to "Accept the friend request from {player}",
        TextKey.FriendBadgeFriends to "Already friends – open profile",
        TextKey.FriendStateAdd to "Add",
        TextKey.FriendStateSent to "Sent",
        TextKey.FriendStateAccept to "Accept",
        TextKey.FriendStateFriends to "Friends",
        TextKey.RecentOpponentsTitle to "Recent opponents",
        TextKey.RecentOpponentsMeta to "Last 10 opponents",
        TextKey.RecentOpponentsMore to "See more",
    )
)
