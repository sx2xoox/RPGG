package gg.resona.admin;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression guard for b41fb4a: {@code /rpgadmin save-all} must not report success until the account
 * document write has finished too, not only the character document write.
 */
class SaveAllFuturesTest {

    @Test
    void waitsForAccountWriteNotJustCharacterWrite() {
        CompletableFuture<Object> character = new CompletableFuture<>();
        CompletableFuture<Object> account = new CompletableFuture<>();
        CompletableFuture<Void> all = AdminCommand.saveAllFutures(
                List.of("player"), s -> character, s -> account);

        character.complete(null);
        assertFalse(all.isDone(), "save-all finished before the account write");

        account.complete(null);
        assertTrue(all.isDone(), "save-all did not finish after both writes");
    }

    @Test
    void waitsForEverySession() {
        CompletableFuture<Object> aChar = CompletableFuture.completedFuture(null);
        CompletableFuture<Object> aAcct = CompletableFuture.completedFuture(null);
        CompletableFuture<Object> bChar = CompletableFuture.completedFuture(null);
        CompletableFuture<Object> bAcct = new CompletableFuture<>();
        CompletableFuture<Void> all = AdminCommand.saveAllFutures(
                List.of("a", "b"),
                s -> s.equals("a") ? aChar : bChar,
                s -> s.equals("a") ? aAcct : bAcct);
        assertFalse(all.isDone(), "second session's account write still pending");
        bAcct.complete(null);
        assertTrue(all.isDone());
    }

    @Test
    void accountWriteFailureFailsSaveAll() {
        CompletableFuture<Object> account = new CompletableFuture<>();
        CompletableFuture<Void> all = AdminCommand.saveAllFutures(
                List.of("player"), s -> CompletableFuture.completedFuture(null), s -> account);
        account.completeExceptionally(new IllegalStateException("disk full"));
        assertTrue(all.isCompletedExceptionally(), "account failure must surface as save-all failure");
        assertThrows(ExecutionException.class, all::get);
    }

    @Test
    void noSessionsCompletesImmediately() {
        assertTrue(AdminCommand.saveAllFutures(List.<String>of(),
                s -> new CompletableFuture<>(), s -> new CompletableFuture<>()).isDone());
    }
}
