package edu.scnu.campuswall.domain.notification.model.valobj;

/** 通知事件类别，编码用于对外契约和持久化。 */
public enum NotificationTypeEnumVO {
    LIKE("like"), COMMENT("comment");
    private final String code;
    NotificationTypeEnumVO(String code) { this.code = code; }
    public String code() { return code; }
    public static boolean supports(String code) {
        for (NotificationTypeEnumVO type : values()) {
            if (type.code.equals(code)) return true;
        }
        return false;
    }
}
