package gg.resona.pack;

import gg.resona.pack.http.PackRouter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackRouterTest {

    private static final String A = "a9993e364706816aba3e25717850c26c9cd0d89d";
    private static final String B = "84983e441c3bd26ebaae4aa1f95129e5e54670f1";

    private static PackRouter.Served served(String sha) {
        return new PackRouter.Served(PackRouter.pathFor("resona-pack", sha), sha, new byte[]{1, 2, 3});
    }

    @Test
    void onlyTheExactPackPathIsServed() {
        PackRouter r = new PackRouter();
        PackRouter.Served a = served(A);
        r.publish(a, 0, 0);
        assertEquals("/resona-pack/" + A + ".zip", a.path());
        PackRouter.Route ok = r.route("GET", a.path(), 0);
        assertSame(a, ((PackRouter.Serve) ok).pack());
        for (String bad : new String[]{"/", "/resona-pack", "/resona-pack/", "/resona-pack/" + B + ".zip",
                "/resona-pack/" + A.toUpperCase() + ".zip", "/resona-pack/" + A + ".zip/", "/resona-pack/" + A,
                "/resona-pack/../resona-pack/" + A + ".zip", "/resona-pack/%2e%2e/" + A + ".zip", "//resona-pack/" + A + ".zip",
                "/RESONA-PACK/" + A + ".zip", "/plugins/Resona/config.yml", "/etc/passwd", "*"}) {
            assertInstanceOf(PackRouter.NotFound.class, r.route("GET", bad, 0), bad);
        }
        assertInstanceOf(PackRouter.NotFound.class, r.route("GET", null, 0));
    }

    @Test
    void onlyGetAndHead() {
        PackRouter r = new PackRouter();
        PackRouter.Served a = served(A);
        r.publish(a, 0, 0);
        assertTrue(((PackRouter.Serve) r.route("HEAD", a.path(), 0)).head());
        for (String m : new String[]{"POST", "PUT", "DELETE", "OPTIONS", "TRACE", "PATCH", "get", "CONNECT"}) {
            assertInstanceOf(PackRouter.MethodNotAllowed.class, r.route(m, a.path(), 0), m);
        }
    }

    @Test
    void nothingPublishedMeansNotFound() {
        PackRouter r = new PackRouter();
        assertInstanceOf(PackRouter.NotFound.class, r.route("GET", "/resona-pack/" + A + ".zip", 0));
    }

    @Test
    void previousVersionStaysAvailableForTheGracePeriod() {
        PackRouter r = new PackRouter();
        PackRouter.Served a = served(A);
        PackRouter.Served b = served(B);
        r.publish(a, 0, 1000);
        r.publish(b, 10_000, 1000);
        assertSame(b, ((PackRouter.Serve) r.route("GET", b.path(), 10_500)).pack());
        assertSame(a, ((PackRouter.Serve) r.route("GET", a.path(), 10_999)).pack());
        assertInstanceOf(PackRouter.NotFound.class, r.route("GET", a.path(), 11_000));
        // republishing the same version keeps the previous one and its deadline
        r.publish(served(B), 10_100, 1000);
        assertInstanceOf(PackRouter.Serve.class, r.route("GET", a.path(), 10_999));
        assertInstanceOf(PackRouter.NotFound.class, r.route("GET", a.path(), 11_000));
        r.clear();
        assertInstanceOf(PackRouter.NotFound.class, r.route("GET", b.path(), 10_500));
    }

    @Test
    void prefixIsValidated() {
        assertThrows(IllegalArgumentException.class, () -> PackRouter.pathFor("../x", A));
        assertThrows(IllegalArgumentException.class, () -> PackRouter.pathFor("a/b", A));
        assertThrows(IllegalArgumentException.class, () -> PackRouter.pathFor("", A));
        assertEquals("/p_1-x/" + A + ".zip", PackRouter.pathFor("p_1-x", A));
    }
}
