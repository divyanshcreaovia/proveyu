-- Messages sent within the same second kept no order. Time now goes down to the millisecond (existing rows are unchanged).
ALTER TABLE chat_messages
    MODIFY created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    MODIFY updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3);
