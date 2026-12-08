package edu.scnu.campuswall.domain.notification.model.valobj;

/** 通知未读状态发生变化；事务提交后再通知在线接收方。 */
public record NotificationUnreadChangedVO(String recipient) {}
