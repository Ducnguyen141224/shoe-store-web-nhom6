package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.model.AssistantConversation;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class AssistantContextWindowTest {
    @Test void usesOnlyTheNewestTwentyInOriginalOrder() {
        var entries=new ArrayList<AssistantConversation.Entry>();
        for (int i=0;i<60;i++) entries.add(new AssistantConversation.Entry("m"+i,i%2==0?"user":"assistant","Tin "+i,List.of(),null,null));
        var context=AssistantContextWindow.recent(entries);
        assertThat(context).hasSize(20);
        assertThat(context.getFirst().content()).isEqualTo("Tin 40");
        assertThat(context.getLast().content()).isEqualTo("Tin 59");
        assertThat(entries).hasSize(60);
    }
    @Test void largeVietnameseMessagesRespectTheByteCeiling() {
        var entry=new AssistantConversation.Entry("x","user","Giày trắng phù hợp đi học. ".repeat(300),List.of(),null,null);
        var context=AssistantContextWindow.recent(Collections.nCopies(20,entry));
        assertThat(context).isNotEmpty().hasSizeLessThan(20);
        assertThat(context.stream().mapToInt(e -> e.content().getBytes(StandardCharsets.UTF_8).length).sum()).isLessThanOrEqualTo(16000);
    }
}
