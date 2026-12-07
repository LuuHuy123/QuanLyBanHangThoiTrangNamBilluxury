package system;

import GUI.MainFrame;
import database.DBConnection;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.sql.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Test-only helpers. All business actions go through the visible Swing controls. */
final class SystemUI {
    private SystemUI() {}
    static Connection db() throws Exception {
        assertEquals("BiluxuryDB_Test", System.getenv("DB_NAME"));
        Connection c = DBConnection.getConnection();
        assertNotNull(c);
        try (Statement s=c.createStatement(); ResultSet r=s.executeQuery("SELECT DB_NAME()")) {
            assertTrue(r.next()); assertEquals("BiluxuryDB_Test",r.getString(1));
        } catch (Exception | AssertionError e) { c.close(); throw e; }
        return c;
    }
    static PreparedStatement bind(Connection c,String sql,Object... args) throws SQLException {
        PreparedStatement p=c.prepareStatement(sql);
        for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
        return p;
    }
    static int count(String sql,Object... args) throws Exception {
        try(Connection c=db(); PreparedStatement p=bind(c,sql,args); ResultSet r=p.executeQuery()) {
            assertTrue(r.next()); return r.getInt(1);
        }
    }
    static void click(Container root,String label) throws Exception {
        JButton b=LoginST.edt(()->LoginST.components(root,JButton.class,x->x.isShowing() && label.equals(x.getText())).stream().findFirst().orElseThrow(()->new AssertionError("Visible button not found: "+label)));
        assertTrue(LoginST.edt(b::isEnabled),"Disabled button: "+label);
        LoginST.click(b);
    }
    static void settled() throws Exception { LoginST.edt(()->null); }
    static <T extends Component> T only(Container root,Class<T> type) {
        List<T> items=LoginST.components(root,type,Component::isShowing);
        assertEquals(1,items.size(),"Expected one visible "+type.getSimpleName()); return items.get(0);
    }
    static JDialog notice(String code,String title,String message) throws Exception {
        JDialog d=LoginST.await(LoginST::dialog,"dialog "+title);
        LoginST.screenshot(d,code);
        assertEquals(title,LoginST.edt(d::getTitle));
        String text=LoginST.edt(()->String.join(" ",LoginST.components(d,JLabel.class,Component::isShowing).stream().map(JLabel::getText).filter(java.util.Objects::nonNull).toList()));
        assertTrue(text.contains(message),"Actual dialog: "+text);
        return d;
    }
    static void dismiss(JDialog d,String button) throws Exception {
        click(d,button);
        LoginST.await(()->d.isShowing()?null:Boolean.TRUE,"dialog close"); settled();
    }
    static void select(JTable t,int row) throws Exception {
        LoginST.edt(()->{
            assertTrue(row>=0 && row<t.getRowCount(),"Row out of range");
            t.setRowSelectionInterval(row,row);
            Rectangle r=t.getCellRect(row,0,true); t.scrollRectToVisible(r);
            t.dispatchEvent(new MouseEvent(t,MouseEvent.MOUSE_CLICKED,System.currentTimeMillis(),0,r.x+3,r.y+3,1,false,MouseEvent.BUTTON1));
            return null;
        });
    }
    static void closeDialogs() throws Exception {
        LoginST.edt(()->{for(Window w:Window.getWindows()) if(w instanceof JDialog && w.isShowing()) w.dispose(); return null;}); settled();
    }
}
