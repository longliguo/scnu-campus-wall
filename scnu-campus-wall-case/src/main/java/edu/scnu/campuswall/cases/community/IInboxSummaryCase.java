package edu.scnu.campuswall.cases.community;

import edu.scnu.campuswall.cases.community.model.InboxCountsView;

public interface IInboxSummaryCase {
    InboxCountsView counts(String user);
}
