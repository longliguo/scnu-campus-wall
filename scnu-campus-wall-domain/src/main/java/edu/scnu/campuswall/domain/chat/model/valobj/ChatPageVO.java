package edu.scnu.campuswall.domain.chat.model.valobj;
import java.util.List;
public record ChatPageVO<T>(List<T> items, boolean hasMore, String nextCursor) {
 public ChatPageVO { items = List.copyOf(items); }
}
