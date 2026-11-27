package edu.scnu.campuswall.domain.task.model.valobj;

/** 通用任务表中已支持的业务类型。 */
public enum TaskTypeEnumVO {
    POST_SEARCH_SYNC("post_search_sync");

    private final String code;

    TaskTypeEnumVO(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
