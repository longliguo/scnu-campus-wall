package edu.scnu.campuswall.cases.community.model;

/** 当前用户的完整未读数，不受列表分页和角标展示上限影响。 */
public record InboxCountsView(long like, long comment, long chat) {}
