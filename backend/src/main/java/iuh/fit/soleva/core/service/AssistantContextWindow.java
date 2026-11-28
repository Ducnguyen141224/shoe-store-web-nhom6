package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.model.AssistantConversation;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class AssistantContextWindow {
    private AssistantContextWindow() { }
    // UTF-8 byte ceiling is a conservative bound; this is not an exact provider token count.
    public static List<AssistantConversation.Entry> recent(List<AssistantConversation.Entry> entries) {
        var recent=new ArrayList<AssistantConversation.Entry>();
        int bytes=0;
        for (int i=entries.size()-1;i>=0 && recent.size()<20;i--) {
            var entry=entries.get(i);
            String text=entry.content();
            if (text.length()>4000) text=text.substring(0,4000);
            int size=text.getBytes(StandardCharsets.UTF_8).length;
            if (bytes+size>16000) break;
            recent.add(new AssistantConversation.Entry(entry.id(),entry.role(),text,List.of(),null,null));
            bytes+=size;
        }
        Collections.reverse(recent);
        return recent;
    }
}
