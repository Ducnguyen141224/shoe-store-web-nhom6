package iuh.fit.soleva;

import iuh.fit.soleva.core.model.AssistantConversation;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.core.service.*;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@SpringBootTest(properties={"soleva.orders.scheduling=false","spring.flyway.enabled=false","app.ai.history.enabled=false",
        "app.ai.rag.enabled=false","spring.ai.model.chat=none","spring.ai.model.embedding=none",
        "spring.ai.model.image=none","spring.ai.model.moderation=none","spring.ai.model.audio.speech=none","spring.ai.model.audio.transcription=none"})
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named="soleva.history.test",matches="true")
class AssistantHistoryIntegrationTest {
    @MockitoBean org.springframework.ai.chat.model.ChatModel chatModel;
    @MockitoBean(name="aiHttpClientCustomizer") org.springframework.boot.web.client.RestClientCustomizer httpCustomizer;
    @MockitoSpyBean AssistantHistoryRepository history;
    @Autowired AssistantMemoryRepository memory;
    @Autowired AssistantHistoryService service;
    @Autowired AssistantHistoryOutboxRepository outbox;
    @Autowired JdbcTemplate jdbc;
    @Autowired MongoTemplate mongo;
    @Autowired TransactionTemplate tx;
    @Autowired MockMvc mvc;
    long owner,other;

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",() -> System.getProperty("soleva.test.url"));
        registry.add("spring.datasource.username",() -> System.getProperty("soleva.test.user","root"));
        registry.add("spring.datasource.password",() -> System.getenv("SOLEVA_TEST_PASSWORD"));
        registry.add("spring.data.mongodb.uri",() -> System.getProperty("soleva.test.mongo.uri"));
    }
    @BeforeEach void fixture() {
        assertThat(System.getProperty("soleva.test.url")).contains("soleva_history_test_");
        assertThat(mongo.getDb().getName()).startsWith("soleva_history_test_");
        reset(history);
        mongo.getCollection("chat_messages").deleteMany(new org.bson.Document());
        mongo.getCollection("chat_conversations").deleteMany(new org.bson.Document());
        jdbc.update("DELETE FROM assistant_history_outbox");
        jdbc.update("DELETE FROM assistant_conversations");
        jdbc.update("DELETE FROM assistant_chat_accounts");
        owner=createUser("history-owner");other=createUser("history-other");
    }
    long createUser(String name) {
        String email=name+"@example.invalid";
        jdbc.update("""
                INSERT INTO users(role_id,full_name,email,normalized_email,password_hash,status)
                SELECT id,?,?,?,'test-unused','ACTIVE' FROM roles WHERE code='CUSTOMER'
                ON DUPLICATE KEY UPDATE status='ACTIVE'
                """,name,email,email);
        return jdbc.queryForObject("SELECT id FROM users WHERE normalized_email=?",Long.class,email);
    }
    void turn(long user,String text) {
        var old=memory.load(user,false);
        var answer=new iuh.fit.soleva.core.dto.AssistantChatResponse("Sole trả lời "+text);
        memory.save(user,old.revision(),old.state().append(text,answer,old.state().latestProducts(),null,null));
    }
    @Test void keepsSeventyMessagesAndReturnsStablePagesOfTwenty() {
        for (int i=0;i<35;i++) turn(owner,"Câu "+i);
        assertThat(memory.load(owner,false).state().messages()).hasSize(20);
        var view=service.current(owner);
        assertThat(view.historyReady()).isTrue();assertThat(view.messages()).hasSize(20);
        assertThat(view.messages().getFirst().content()).isEqualTo("Câu 25");
        var all=new ArrayList<>(view.messages());String before=view.before();boolean more=view.hasMore();
        while (more) { var page=service.older(owner,view.id(),Long.parseLong(before));all.addAll(0,page.messages());before=page.before();more=page.hasMore(); }
        assertThat(all).hasSize(70);assertThat(all.stream().map(AssistantConversation.Entry::id).distinct()).hasSize(70);
        assertThat(all.getFirst().content()).isEqualTo("Câu 0");assertThat(all.getLast().content()).isEqualTo("Sole trả lời Câu 34");
        assertThat(mongo.getCollection("chat_messages").countDocuments()).isEqualTo(70);
        assertThat(service.list(owner).getFirst().messageCount()).isEqualTo(70);
    }
    @Test void newConversationPreservesOldHistoryAndSwitchRejectsStaleTabsAndWrongOwner() throws Exception {
        turn(owner,"Phiên cũ");var first=service.current(owner);
        var second=service.start(owner);turn(owner,"Phiên mới");
        assertThat(second.id()).isNotEqualTo(first.id());assertThat(service.list(owner)).hasSize(2);
        assertThatThrownBy(() -> memory.save(owner,first.revision(),AssistantConversation.empty())).hasMessageContaining("Hội thoại đã thay đổi");
        var restored=service.activate(owner,first.id());
        assertThat(restored.messages().getFirst().content()).isEqualTo("Phiên cũ");
        assertThat(service.older(owner,first.id(),Long.MAX_VALUE).messages()).hasSize(2);
        var principal=new AccountPrincipal(other,"history-other@example.invalid","unused","CUSTOMER","ACTIVE",0);
        mvc.perform(get("/api/v1/assistant/history/conversations/"+first.id()+"/messages?before=999999999999").with(user(principal))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/assistant/history/conversations/"+first.id()+"/activate").with(user(principal)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/assistant/history/conversations").with(user(principal))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }
    @Test void replayAfterLostAcknowledgementNeverDuplicatesMessages() {
        turn(owner,"Replay");var events=outbox.pending(owner);
        for (var event:events) {history.apply(event);history.apply(event);}
        assertThat(service.flush(owner)).isTrue();
        assertThat(mongo.getCollection("chat_messages").countDocuments()).isEqualTo(2);
        assertThat(service.list(owner).getFirst().messageCount()).isEqualTo(2);
    }
    @Test void unavailableMongoQueuesEveryTurnAndRecoversWithoutLosingTrimmedMessages() {
        doThrow(new IllegalStateException("injected Mongo outage")).when(history).apply(any());
        for (int i=0;i<15;i++) turn(owner,"Chờ lưu "+i);
        var unavailable=service.current(owner);
        assertThat(unavailable.historyReady()).isFalse();assertThat(unavailable.messages()).hasSize(20);
        assertThat(outbox.pending(owner)).isNotEmpty();
        reset(history);
        assertThat(service.flush(owner)).isTrue();
        assertThat(mongo.getCollection("chat_messages").countDocuments()).isEqualTo(30);
        assertThat(service.current(owner).hasMore()).isTrue();
    }
    @Test void mariaRollbackCannotExportUncommittedChat() {
        var old=memory.load(owner,false);service.flush(owner);
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {turn(owner,"Không được lưu");throw new IllegalStateException("rollback");})).hasMessage("rollback");
        assertThat(memory.load(owner,false).revision()).isEqualTo(old.revision());
        assertThat(service.flush(owner)).isTrue();assertThat(mongo.getCollection("chat_messages").countDocuments()).isZero();
    }
    @Test void explicitDeletionRemovesContentAndOldEventsCannotRestoreIt() {
        turn(owner,"Nội dung cần xóa");var events=outbox.pending(owner);var first=service.current(owner);
        var next=service.delete(owner,first.id());
        assertThat(next.id()).isNotEqualTo(first.id());
        assertThat(memory.owns(owner,first.id())).isFalse();
        assertThat(mongo.getCollection("chat_messages").countDocuments()).isZero();
        for (var event:events) history.apply(event);
        assertThat(mongo.getCollection("chat_messages").countDocuments()).isZero();
        assertThat(service.list(owner)).hasSize(1);
        assertThatThrownBy(() -> service.activate(owner,first.id())).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
    @Test void simultaneousFirstVisitsCreateOnlyOneActiveConversation() throws Exception {
        var start=new java.util.concurrent.CountDownLatch(1);
        try (var pool=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var tasks=new ArrayList<java.util.concurrent.Future<AssistantMemoryRepository.Snapshot>>();
            for(int i=0;i<8;i++) tasks.add(pool.submit(() -> {start.await();return memory.load(owner,false);}));
            start.countDown();var ids=new HashSet<String>();
            for(var task:tasks) ids.add(task.get(15,java.util.concurrent.TimeUnit.SECONDS).conversationId());
            assertThat(ids).hasSize(1);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM assistant_conversations WHERE user_id=?",Integer.class,owner)).isEqualTo(1);
    }
}
