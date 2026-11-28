package edu.scnu.campuswall.infrastructure.dao.po;

/** 用户资料及头像标识的持久化读取结果。 */
public record ProfilePO(String userCode, String nickname, String verificationStatus, String campusRole, String mediaCode) {}
