package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import iuh.fit.soleva.core.dto.BankHookDtos.ReconcileResult;
import iuh.fit.soleva.core.repository.CheckoutDataRepository;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BankHookSyncServiceTest {
    HttpServer server;
    CheckoutDataRepository data;
    BankHookReconciliationService reconcile;
    BankHookSyncService service;
    final List<String> requests = new CopyOnWriteArrayList<>();
    Function<String,String> response;

    @BeforeEach void setup() throws Exception {
        data=mock(CheckoutDataRepository.class);
        reconcile=mock(BankHookReconciliationService.class);
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        response=query->"{\"items\":[]}";
        server.createContext("/api/v1/transactions", exchange->{
            String query=exchange.getRequestURI().getRawQuery();
            requests.add(query);
            String body=response.apply(query);
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type","application/json");
            exchange.sendResponseHeaders(200,bytes.length);
            try(var out=exchange.getResponseBody()){out.write(bytes);}
        });
        server.start();
        service=new BankHookSyncService(reconcile,data,new ObjectMapper(),true,
                "http://127.0.0.1:"+server.getAddress().getPort(),"test-key");
    }
    @AfterEach void stop(){server.stop(0);}
    Map<String,Object> target(long id){return Map.of("id",id,"reference","SLVABCDEF"+id+"R0","order_code","SLVABCDEF"+id);}
    String transaction(long id){return "{\"id\":"+id+",\"transferType\":\"in\",\"transferAmount\":100000,\"code\":\"SLVABCDEF1R0\"}";}

    @Test void retrievesOldTransferByOrderWhenItIsMissingFromLatestTwoHundred() {
        when(data.query(contains("ORDER BY p.id LIMIT 10"),eq(0L))).thenReturn(List.of(target(1)));
        response=query->query.contains("orderCode=SLVABCDEF1R0")?"{\"items\":["+transaction(1)+"]}":"{\"items\":[]}";
        when(reconcile.reconcile(any(),eq("pull"),anyString())).thenReturn(new ReconcileResult("PAID","",null,null,null,null));
        assertThat(service.syncNow().paid()).isEqualTo(1);
        assertThat(requests).contains("limit=200","limit=200&orderCode=SLVABCDEF1R0","limit=200&orderCode=SLVABCDEF1");
    }

    @Test void catchesUpAcrossBatchesAndWrapsToUnresolvedOlderPayments() {
        when(data.query(contains("ORDER BY p.id LIMIT 10"),eq(0L))).thenReturn(List.of(target(10)));
        when(data.query(contains("ORDER BY p.id LIMIT 10"),eq(10L))).thenReturn(List.of(target(20)));
        when(data.query(contains("ORDER BY p.id LIMIT 10"),eq(20L))).thenReturn(List.of());
        service.syncNow();
        ReflectionTestUtils.setField(service,"nextCatchUpAt",0L);service.syncNow();
        ReflectionTestUtils.setField(service,"nextCatchUpAt",0L);service.syncNow();
        verify(data,times(2)).query(contains("ORDER BY p.id LIMIT 10"),eq(0L));
        assertThat(requests).contains("limit=200&orderCode=SLVABCDEF20R0");
    }

    @Test void malformedCatchUpResponseDoesNotAdvanceCursorAndIsRetried() {
        when(data.query(contains("ORDER BY p.id LIMIT 10"),eq(0L))).thenReturn(List.of(target(1)));
        response=query->query.contains("orderCode")?"{\"error\":\"temporary\"}":"{\"items\":[]}";
        service.syncNow();
        response=query->"{\"items\":[]}";
        ReflectionTestUtils.setField(service,"nextCatchUpAt",0L);
        service.syncNow();
        verify(data,times(2)).query(contains("ORDER BY p.id LIMIT 10"),eq(0L));
        verifyNoInteractions(reconcile);
    }

    @Test void failedHistoricalLookupDoesNotBlockNewPayments() {
        when(data.query(contains("ORDER BY p.id LIMIT 10"),eq(0L))).thenReturn(List.of(target(1)));
        response=query->query.contains("orderCode")?"{\"error\":\"temporary\"}":"{\"items\":["+transaction(1)+"]}";
        when(reconcile.reconcile(any(),eq("pull"),anyString())).thenReturn(new ReconcileResult("PAID","",null,null,null,null));
        assertThat(service.syncNow().paid()).isEqualTo(1);
    }

    @Test void repeatedRowsFromRecentAndTargetedQueriesAreReconciledOncePerSync() {
        when(data.query(contains("ORDER BY p.id LIMIT 10"),eq(0L))).thenReturn(List.of(target(1)));
        response=query->"{\"items\":["+transaction(1)+"]}";
        when(reconcile.reconcile(any(),eq("pull"),anyString())).thenReturn(new ReconcileResult("DUPLICATE","",null,null,null,null));
        assertThat(service.syncNow().fetched()).isEqualTo(1);
        verify(reconcile,times(1)).reconcile(any(),eq("pull"),anyString());
    }

    @Test void cancelledPaymentsRemainEligibleForCatchUpAfterTwentyFourHours() {
        when(data.one(contains("SELECT COUNT(*) AS n"))).thenAnswer(call->{
            assertThat((String)call.getArgument(0)).doesNotContain("24 HOUR");
            return Map.of("n",1);
        });
        service.pollPendingBankQr();
        assertThat(requests).contains("limit=200");
    }
}
