-- #197: at most N new friend requests per player per Vietnam day. A separate counter so that
-- cancelling or re-sending a request cannot reset the cap.
CREATE TABLE friend_request_daily_counts (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    request_day DATE NOT NULL,
    sent_count INTEGER NOT NULL CHECK (sent_count > 0),
    PRIMARY KEY (user_id, request_day)
);
