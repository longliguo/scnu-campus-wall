package edu.scnu.campuswall.domain.post.model.valobj;

import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
public record OwnPostRecordVO(PostAggregate post, String status, String reason) {
}
