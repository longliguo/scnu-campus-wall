-- 适用于仍保留以下 CHECK 的存量库；先核对 information_schema.TABLE_CONSTRAINTS，跳过已不存在的约束。
-- 仅移除 CHECK，不修改数据、主键、唯一索引或 NOT NULL。禁止退回 COPY。
SET SESSION lock_wait_timeout = 15;
ALTER TABLE campus_user DROP CHECK chk_campus_user_deleted, DROP CHECK chk_user_verification, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE media_object DROP CHECK chk_media_content_type, DROP CHECK chk_media_size, DROP CHECK chk_media_status, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE notification DROP CHECK chk_notification_event, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE post DROP CHECK chk_post_contact, DROP CHECK chk_post_pin_order, DROP CHECK chk_post_pinned, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE post_category DROP CHECK chk_category_publishable, DROP CHECK chk_post_category_deleted, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE post_comment DROP CHECK chk_comment_content, DROP CHECK chk_comment_reply, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE post_media DROP CHECK chk_post_media_position, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE report_media DROP CHECK chk_report_media_position, ALGORITHM=INPLACE, LOCK=NONE;
ALTER TABLE task DROP CHECK chk_task_status, ALGORITHM=INPLACE, LOCK=NONE;
