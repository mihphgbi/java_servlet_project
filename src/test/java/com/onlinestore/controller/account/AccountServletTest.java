package com.onlinestore.controller.account;

import com.onlinestore.listener.ApplicationContextKeys;
import com.onlinestore.exception.DataAccessException;
import com.onlinestore.model.AuthenticatedUser;
import com.onlinestore.model.User;
import com.onlinestore.model.UserRole;
import com.onlinestore.model.UserStatus;
import com.onlinestore.service.account.AccountService;
import com.onlinestore.util.SessionKeys;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.ConsoleHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AccountServletTest {
    @Test
    void accountListShowsCreatorColumnOnlyToAdmin() throws Exception {
        for (UserRole role : List.of(UserRole.ADMIN, UserRole.AGENT)) {
            Fixture fixture = new Fixture(role, "/admin/accounts");
            fixture.servlet.doGet(fixture.request, fixture.response);
            assertEquals("/WEB-INF/views/management/accounts.jsp", fixture.forwardedPath);
            assertEquals(role == UserRole.ADMIN, fixture.attributes.get("showAccountCreator"));
        }
    }

    @Test
    void managementProfileUsesAdminViewAndProfileFormPath() throws Exception {
        Fixture fixture = new Fixture(UserRole.ADMIN, "/admin/account");
        fixture.servlet.doGet(fixture.request, fixture.response);
        assertEquals("/WEB-INF/views/management/profile.jsp", fixture.forwardedPath);
        assertEquals("/admin/account", fixture.attributes.get("profilePath"));
        assertEquals("account", fixture.attributes.get("activePage"));
    }

    @Test
    void customerProfileKeepsCustomerView() throws Exception {
        Fixture fixture = new Fixture(UserRole.CUSTOMER, "/account");
        fixture.servlet.doGet(fixture.request, fixture.response);
        assertEquals("/WEB-INF/views/account/index.jsp", fixture.forwardedPath);
        assertEquals("/account", fixture.attributes.get("profilePath"));
    }

    @Test
    void agentOpeningCustomerProfileIsRedirectedToAdmin() throws Exception {
        Fixture fixture = new Fixture(UserRole.AGENT, "/account");
        fixture.servlet.doGet(fixture.request, fixture.response);
        assertEquals("/store/admin/account", fixture.redirectedPath);
    }

    @Test
    void savingAdminProfileRedirectsWithinAdmin() throws Exception {
        Fixture fixture = new Fixture(UserRole.ADMIN, "/admin/account");
        fixture.servlet.doPost(fixture.request, fixture.response);
        assertEquals("/store/admin/account", fixture.redirectedPath);
    }

    @Test
    void invalidProfileKeepsInlineEditorOpenAndRetainsSubmittedValuesForBothLayouts() throws Exception {
        for (UserRole role : java.util.List.of(UserRole.ADMIN, UserRole.CUSTOMER)) {
            Fixture fixture = new Fixture(role, role == UserRole.ADMIN ? "/admin/account" : "/account");
            fixture.profileUpdateResult = AccountService.ProfileUpdateResult.invalidInput(Map.of("phone", "Số điện thoại không hợp lệ."));
            fixture.parameters.put("fullName", "Tên vừa nhập");
            fixture.parameters.put("phone", "invalid-phone");
            fixture.servlet.doPost(fixture.request, fixture.response);
            assertEquals(400, fixture.statusCode);
            assertEquals(true, fixture.attributes.get("profileEditOpen"));
            assertEquals("Tên vừa nhập", fixture.attributes.get("profileFullName"));
            assertEquals("invalid-phone", fixture.attributes.get("profilePhone"));
            assertEquals("Actor", ((User) fixture.attributes.get("account")).getFullName());
        }
    }

    @Test
    void caughtDataFailureWritesRouteAndFullCauseToConsole() throws Throwable {
        Fixture fixture = new Fixture(UserRole.ADMIN, "/admin/account");
        fixture.profileFailure = new DataAccessException("Simulated data failure", new IllegalStateException("Simulated root cause"));

        String output = captureConsole(() -> fixture.servlet.doGet(fixture.request, fixture.response));

        assertEquals(503, fixture.statusCode);
        assertTrue(output.contains("GET /admin/account"));
        assertTrue(output.contains("DataAccessException: Simulated data failure"));
        assertTrue(output.contains("Caused by: java.lang.IllegalStateException: Simulated root cause"));
        assertFalse(output.contains("private-query-token"));
    }

    @Test
    void malformedIdWritesWarningWithoutSubmittedValue() throws Throwable {
        Fixture fixture = new Fixture(UserRole.ADMIN, "/admin/accounts/edit");
        fixture.parameters.put("id", "private-submitted-value");

        String output = captureConsole(() -> fixture.servlet.doGet(fixture.request, fixture.response));

        assertEquals(400, fixture.statusCode);
        assertTrue(output.contains("Tham số id"));
        assertFalse(output.contains("private-submitted-value"));
    }

    private String captureConsole(Executable action) throws Throwable {
        Logger logger = Logger.getLogger(AccountServlet.class.getName());
        PrintStream previousError = System.err;
        Level previousLevel = logger.getLevel();
        boolean previousUseParentHandlers = logger.getUseParentHandlers();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ConsoleHandler console = null;
        try (PrintStream capturedError = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setErr(capturedError);
            console = new ConsoleHandler();
            console.setEncoding(StandardCharsets.UTF_8.name());
            console.setLevel(Level.ALL);
            console.setFormatter(new SimpleFormatter());
            logger.setLevel(Level.ALL);
            logger.setUseParentHandlers(false);
            logger.addHandler(console);
            action.execute();
            console.flush();
            return bytes.toString(StandardCharsets.UTF_8);
        } finally {
            if (console != null) {
                logger.removeHandler(console);
                console.close();
            }
            logger.setLevel(previousLevel);
            logger.setUseParentHandlers(previousUseParentHandlers);
            System.setErr(previousError);
        }
    }

    private static class Fixture {
        private final Map<String, Object> attributes = new HashMap<>();
        private final Map<String, Object> sessionValues = new HashMap<>();
        private final Map<String, String> parameters = new HashMap<>();
        private final AccountServlet servlet = new AccountServlet();
        private final HttpServletRequest request;
        private final HttpServletResponse response;
        private String forwardedPath;
        private String redirectedPath;
        private int statusCode;
        private DataAccessException profileFailure;
        private AccountService.ProfileUpdateResult profileUpdateResult;

        Fixture(UserRole role, String path) throws Exception {
            User user = new User(17, "actor@example.test", "hash", "Actor", null, null, role, UserStatus.ACTIVE, true);
            sessionValues.put(SessionKeys.AUTHENTICATED_USER, AuthenticatedUser.from(user));
            AccountService service = new AccountService(null, null, null, null, null, null, null, null) {
                @Override
                public Optional<User> getProfile(long id) {
                    if (profileFailure != null) throw profileFailure;
                    return Optional.of(user);
                }

                @Override
                public AccountListResult listAccounts(AuthenticatedUser actor, String keyword, String selectedRole,
                                                      int requestedPage, int requestedSize) {
                    return new AccountListResult(AccountListStatus.SUCCESS, List.of(), 1, 20, false, Map.of());
                }

                @Override
                public ProfileUpdateResult updateProfile(long id, String fullName, String phone, String address) {
                    return profileUpdateResult == null ? ProfileUpdateResult.success(user) : profileUpdateResult;
                }
            };
            HttpSession session = proxy(HttpSession.class, (p, method, args) -> switch (method.getName()) {
                case "getAttribute" -> sessionValues.get(args[0]);
                case "setAttribute" -> sessionValues.put((String) args[0], args[1]);
                default -> null;
            });
            ServletContext context = proxy(ServletContext.class, (p, method, args) ->
                    method.getName().equals("getAttribute") && ApplicationContextKeys.ACCOUNT_SERVICE.equals(args[0]) ? service : null);
            servlet.init(proxy(ServletConfig.class, (p, method, args) -> method.getName().equals("getServletContext") ? context : null));
            request = proxy(HttpServletRequest.class, (p, method, args) -> switch (method.getName()) {
                case "getSession" -> session;
                case "getServletPath" -> path;
                case "getMethod" -> "GET";
                case "getParameter" -> parameters.get(args[0]);
                case "getQueryString" -> "token=private-query-token";
                case "getContextPath" -> "/store";
                case "getAttribute" -> attributes.get(args[0]);
                case "setAttribute" -> attributes.put((String) args[0], args[1]);
                case "getRequestDispatcher" -> {
                    forwardedPath = (String) args[0];
                    yield proxy(RequestDispatcher.class, (dispatcher, operation, values) -> null);
                }
                default -> null;
            });
            response = proxy(HttpServletResponse.class, (p, method, args) -> {
                if (method.getName().equals("sendRedirect")) redirectedPath = (String) args[0];
                if (method.getName().equals("sendError") || method.getName().equals("setStatus")) statusCode = (Integer) args[0];
                return null;
            });
        }
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
}
