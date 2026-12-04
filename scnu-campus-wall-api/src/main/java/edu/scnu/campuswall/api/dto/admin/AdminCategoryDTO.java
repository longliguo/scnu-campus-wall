package edu.scnu.campuswall.api.dto.admin;

/** 仅组织管理端分类契约，代码仅在创建时设置。 */
public final class AdminCategoryDTO {
    private AdminCategoryDTO() {}
    public record CreateRequestDTO(String code, String label, Integer sortOrder, Boolean publishable) {}
    public record UpdateRequestDTO(String label, Integer sortOrder, Boolean publishable) {}
    public record CategoryResponseDTO(String id, String code, String label, int sortOrder, boolean publishable) {}
}
