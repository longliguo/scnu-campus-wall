package edu.scnu.campuswall.cases.community.model;

import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;

/** Case 层组装的帖子展示数据；系统帖子没有用户资料。 */
public record PostView(PostAggregate post, ProfileEntity author, InteractionVO reaction, String contactAccount) {}
