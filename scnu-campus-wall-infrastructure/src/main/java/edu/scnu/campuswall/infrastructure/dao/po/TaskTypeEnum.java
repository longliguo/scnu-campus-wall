package edu.scnu.campuswall.infrastructure.dao.po;

/** 通用任务表中已支持的业务类型。 */
public enum TaskTypeEnum {
    POST_SEARCH_SYNC("post_search_sync");

    private final String code;

    TaskTypeEnum(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
