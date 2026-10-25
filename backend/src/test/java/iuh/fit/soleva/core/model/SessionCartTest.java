package iuh.fit.soleva.core.model;

import org.junit.jupiter.api.Test;
import java.io.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class SessionCartTest {
    @Test void mergesSameVariantAndReplacesAbsoluteQuantity() {
        SessionCart cart=new SessionCart(); cart.addItem(1,2,0); cart.addItem(1,3,1);
        assertEquals(1,cart.getLineCount()); assertEquals(5,cart.getTotalQuantity());
        cart.putQuantity(1,2,2); cart.putQuantity(2,1,3);
        assertEquals(3,cart.getTotalQuantity()); assertEquals(4,cart.getVersion());
    }
    @Test void invalidOperationsDoNotMutateCart() {
        SessionCart cart=new SessionCart();
        assertThrows(IllegalArgumentException.class,() -> cart.addItem(0,1,0));
        assertThrows(IllegalArgumentException.class,() -> cart.addItem(1,0,0));
        assertThrows(IllegalArgumentException.class,() -> cart.addItem(1,-1,0));
        assertThrows(IllegalArgumentException.class,() -> cart.addItem(1,1,-1));
        cart.addItem(1,Integer.MAX_VALUE,0);
        assertThrows(IllegalArgumentException.class,() -> cart.addItem(1,1,1));
        assertEquals(1,cart.getVersion()); assertEquals(Integer.MAX_VALUE,cart.getTotalQuantity());
    }
    @Test void staleVersionCannotOverwriteCurrentState() {
        SessionCart cart=new SessionCart(); cart.addItem(1,2,0);
        var ex=assertThrows(CartVersionConflictException.class,() -> cart.setQuantity(1,5,0));
        assertEquals(0,ex.getExpectedVersion()); assertEquals(1,ex.getActualVersion());
        assertEquals(2,cart.getTotalQuantity());
    }
    @Test void noOpsDoNotIncrementVersionButStillRejectStaleRequests() {
        SessionCart cart=new SessionCart(); cart.addItem(1,2,0);
        cart.setQuantity(1,2,1); cart.removeItem(9,1); cart.removeCoupon(1);
        assertEquals(1,cart.getVersion());
        assertThrows(CartVersionConflictException.class,() -> cart.removeItem(9,0));
        assertThrows(IllegalArgumentException.class,() -> cart.setQuantity(9,1,1));
    }
    @Test void couponNormalizationRemovalAndClear() {
        SessionCart cart=new SessionCart(); cart.addItem(1,1,0); cart.selectCoupon(" soleva10 ",1);
        cart.selectCoupon("SOLEVA10",2); assertEquals(2,cart.getVersion());
        assertEquals("SOLEVA10",cart.getCouponCode());
        cart.removeCoupon(2); assertNull(cart.getCouponCode());
        cart.selectCoupon("CODE",3); cart.clear(4);
        assertEquals(5,cart.getVersion()); assertTrue(cart.getItems().isEmpty()); assertNull(cart.getCouponCode());
        cart.clear(5); assertEquals(5,cart.getVersion());
    }
    @Test void snapshotsCannotMutateInternalState() {
        SessionCart cart=new SessionCart(); cart.addItem(1,1,0);
        var items=cart.getItems();
        assertThrows(UnsupportedOperationException.class,items::clear);
        cart.addItem(2,1,1); assertEquals(1,items.size());
    }
    @Test void serializationPreservesCartIdentityItemsAndVersion() throws Exception {
        SessionCart cart=new SessionCart(); cart.addItem(101,2,0); cart.selectCoupon("ABC",1);
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ObjectOutputStream output=new ObjectOutputStream(bytes)) { output.writeObject(cart); }
        SessionCart restored;
        try(ObjectInputStream input=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) { restored=(SessionCart)input.readObject(); }
        assertEquals(cart.getIdentity(),restored.getIdentity()); assertEquals(cart.getItems(),restored.getItems());
        assertEquals(2,restored.getVersion()); assertEquals("ABC",restored.getCouponCode());
        restored.addItem(202,1,2); assertEquals(1,cart.getLineCount());
    }
    @Test void concurrentMutationsWithSameVersionAllowOnlyOneWinner() throws Exception {
        SessionCart cart=new SessionCart();
        try(ExecutorService pool=Executors.newFixedThreadPool(2)) {
            CyclicBarrier barrier=new CyclicBarrier(2);
            Callable<Boolean> write=() -> { barrier.await(5,TimeUnit.SECONDS); try { cart.addItem(1,1,0); return true; } catch(CartVersionConflictException ex) { return false; } };
            Future<Boolean> a=pool.submit(write), b=pool.submit(write);
            assertNotEquals(a.get(5,TimeUnit.SECONDS),b.get(5,TimeUnit.SECONDS));
        }
        assertEquals(1,cart.getTotalQuantity()); assertEquals(1,cart.getVersion());
    }
}
