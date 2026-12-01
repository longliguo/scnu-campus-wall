package edu.scnu.campuswall.types.paging;


import edu.scnu.campuswall.types.exception.BusinessException;

/** 分页参数校验和偏移量计算。 */
public final class Pagination {
    private Pagination() {}

    public static long offset(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw BusinessException.invalid("页码至少为 1，每页最多 100 条");
        }
        return (long) (page - 1) * size;
    }

}
