package edu.scnu.campuswall.domain.post.model.valobj;

import edu.scnu.campuswall.types.exception.BusinessException;
import java.util.Arrays;

public enum CategoryEnumVO {
    USED("used", "二手闲置"), HELP("help", "打听求助"), LIFE("life", "分享生活"),
    TALK("talk", "吐槽爆料"), SOCIAL("social", "恋爱社交"), GROUP("group", "拼车拼单"),
    FEATURE("feature", "校花校草");

    private final String code;
    private final String label;

    CategoryEnumVO(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() { return code; }
    public String label() { return label; }
    public boolean publishable() { return this != FEATURE; }

    public static CategoryEnumVO of(String code) {
        return Arrays.stream(values()).filter((CategoryEnumVO item) -> item.code.equals(code)).findFirst()
                .orElseThrow(() -> BusinessException.invalid("请选择有效的帖子分类"));
    }
}
