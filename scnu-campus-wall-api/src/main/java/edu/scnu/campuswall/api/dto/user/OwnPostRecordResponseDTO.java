package edu.scnu.campuswall.api.dto.user;

import edu.scnu.campuswall.api.dto.user.PostDTO.PostResponseDTO;
public record OwnPostRecordResponseDTO(PostResponseDTO post, String status, String reason) {
}
