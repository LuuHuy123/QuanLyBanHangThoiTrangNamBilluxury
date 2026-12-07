package system;

import GUI.LoginFrame;
import GUI.MainFrame;
import database.DBConnection;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.sql.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.*;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;

class LoginST {
    private LoginFrame login;
    private String id;
    private static final Path EVIDENCE = Path.of("out", "system-evidence");

    // Swing components must be read and changed on the event dispatch thread.
    static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeLater(task);
        return task.get(30, TimeUnit.SECONDS);
    }
    static <T> T await(Callable<T> probe, String description) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        do {
            T value = edt(probe);
            if (value != null) return value;
            Thread.sleep(100);
        } while (System.nanoTime() < end);
        throw new AssertionError("Timed out: " + description);
    }
    static <T extends Component> List<T> components(Container root, Class<T> type, Predicate<T> filter) {
        List<T> result = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (type.isInstance(c) && filter.test(type.cast(c))) result.add(type.cast(c));
            if (c instanceof Container nested) result.addAll(components(nested, type, filter));
        }
        return result;
    }
    static JButton button(Container root, String text) {
        return components(root, JButton.class, b -> text.equals(b.getText()) && b.isVisible())
                .stream().findFirst().orElseThrow(() -> new AssertionError("Button not found: " + text));
    }
    static <T extends Window> T showing(Class<T> type) {
        for (Window w : Window.getWindows()) if (type.isInstance(w) && w.isShowing()) return type.cast(w);
        return null;
    }
    static JDialog dialog() { return showing(JDialog.class); }
    static void click(JButton b) { SwingUtilities.invokeLater(b::doClick); }
    static void screenshot(Window window, String name) throws Exception {
        // Capture the actual window on the desktop; may be clipped if screen is too small.
        Rectangle bounds = edt(() -> new Rectangle(window.getLocationOnScreen(), window.getSize()));
        Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        Rectangle visible = bounds.intersection(screen);
        if (visible.isEmpty()) throw new IllegalStateException("Window outside primary screen");
        Files.createDirectories(EVIDENCE);
        BufferedImage image = new Robot().createScreenCapture(visible);
        ImageIO.write(image, "png", EVIDENCE.resolve(name + ".png").toFile());
    }
    @BeforeAll static void safeDatabase() throws Exception {
        assertEquals("BiluxuryDB_Test", System.getenv("DB_NAME"), "Do not test the original database");
        assertFalse(GraphicsEnvironment.isHeadless(), "A visible desktop is required");
        try (Connection c = DBConnection.getConnection()) {
            assertNotNull(c, "JDBC connection failed");
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT DB_NAME()")) {
                assertTrue(rs.next()); assertEquals("BiluxuryDB_Test", rs.getString(1));
            }
        }
    }
    @BeforeEach void open() throws Exception {
        login = edt(() -> { LoginFrame frame = new LoginFrame(); frame.setVisible(true); return frame; });
    }
    @AfterEach void close() throws Exception {
        // Close dialogs first, then any main window via its real logout action, then login windows.
        // No production code is changed. Existing application timers may live until runner exits.
        edt(() -> { for (Window w : Window.getWindows()) if (w instanceof JDialog) w.dispose(); return null; });
        MainFrame main = edt(() -> showing(MainFrame.class));
        if (main != null) {
            click(edt(() -> button(main, "ĐĂNG XUẤT")));
            await(() -> showing(LoginFrame.class), "logout during cleanup");
        }
        edt(() -> { for (Window w : Window.getWindows()) if (w.isDisplayable()) w.dispose(); return null; });
    }
    void enter(boolean admin, String user, String password) throws Exception {
        edt(() -> {
            List<JButton> cards = components(login, JButton.class, b -> b.getClass().getSimpleName().equals("RoleCardButton"));
            assertEquals(2, cards.size(), "Role selection layout changed");
            cards.get(admin ? 0 : 1).doClick();
            List<JTextField> users = components(login, JTextField.class, t -> !(t instanceof JPasswordField));
            List<JPasswordField> passwords = components(login, JPasswordField.class, t -> true);
            assertEquals(1, users.size()); assertEquals(1, passwords.size());
            users.get(0).setText(user); passwords.get(0).setText(password);
            return null;
        });
        click(edt(() -> button(login, "Đăng nhập")));
    }
    void rejected(String code, String user, String pass, String title) throws Exception {
        enter(true, user, pass);
        JDialog d = await(LoginST::dialog, "login response");
        screenshot(d, code);
        assertEquals(title, edt(d::getTitle));
        assertTrue(edt(login::isShowing));
        assertNull(edt(() -> showing(MainFrame.class)), "Main application must not open");
        click(edt(() -> button(d, "Đã hiểu")));
    }
    static String password(String role) {
        String value = System.getenv("ST_PASSWORD_" + role);
        if (value == null || value.isEmpty()) value = System.getenv("ST_DEMO_PASSWORD");
        if (value == null || value.isEmpty()) throw new IllegalStateException("Demo login password is not set");
        return value;
    }
    MainFrame accepted(String code, String user, String role, String label) throws Exception {
        enter(role.equals("ADMIN"), user, password(role));
        // If an error dialog appears, fail with the actual title rather than waiting indefinitely.
        Window response = await(() -> {
            MainFrame m = showing(MainFrame.class);
            if (m != null) return m;
            JDialog d = dialog();
            return d != null && !"Đăng nhập thành công".equals(d.getTitle()) ? d : null;
        }, "main application for " + user);
        screenshot(response, code);
        assertTrue(response instanceof MainFrame, "Unexpected login dialog: " + (response instanceof JDialog d ? edt(d::getTitle) : ""));
        MainFrame main = (MainFrame) response;
        assertTrue(edt(() -> components(main, JLabel.class, l -> label.equals(l.getText()) && l.isShowing()).size() > 0), "Incorrect displayed role");
        String expectedUser = role.equals("ADMIN") ? "Admin" : user;
        assertTrue(edt(() -> components(main, JLabel.class, l -> expectedUser.equals(l.getText()) && l.isShowing()).size() > 0), "Incorrect displayed user");
        assertFalse(edt(login::isShowing), "Login window should close");
        return main;
    }
    @Test @DisplayName("ST-TK-01 | Empty credentials") void tc01() throws Exception { rejected("ST-TK-01", "", "", "Thiếu thông tin"); }
    @Test @DisplayName("ST-TK-02 | Missing password") void tc02() throws Exception { rejected("ST-TK-02", "admin", "", "Thiếu thông tin"); }
    @Test @DisplayName("ST-TK-03 | Incorrect password") void tc03() throws Exception { rejected("ST-TK-03", "admin", "WrongPass987", "Đăng nhập thất bại"); }
    @Test @DisplayName("ST-TK-04 | Unknown account") void tc04() throws Exception { rejected("ST-TK-04", "testnotexist999", "Test123456", "Đăng nhập thất bại"); }
    @Test @DisplayName("ST-TK-05 | Administrator login") void tc05() throws Exception { accepted("ST-TK-05", "admin", "ADMIN", "Quản trị viên"); }
    @Test @DisplayName("ST-TK-06 | Logout") void tc06() throws Exception {
        MainFrame m = accepted("ST-TK-06-before", "admin", "ADMIN", "Quản trị viên");
        click(edt(() -> button(m, "ĐĂNG XUẤT")));
        LoginFrame next = await(() -> showing(LoginFrame.class), "login screen after logout");
        screenshot(next, "ST-TK-06");
        assertFalse(edt(m::isShowing));
        assertEquals("Chọn vai trò đăng nhập", edt(next::getTitle));
    }
    @Test @DisplayName("ST-TK-07 | Sales employee login") void tc07() throws Exception { accepted("ST-TK-07", "banhang", "STAFF", "Nhân viên bán hàng"); }
    @Test @DisplayName("ST-TK-08 | Warehouse login") void tc08() throws Exception { accepted("ST-TK-08", "kho", "WAREHOUSE", "Nhân viên kho"); }
    @Test @DisplayName("ST-TK-09 | Accountant login") void tc09() throws Exception { accepted("ST-TK-09", "ketoan", "ACCOUNTANT", "Kế toán"); }
}
