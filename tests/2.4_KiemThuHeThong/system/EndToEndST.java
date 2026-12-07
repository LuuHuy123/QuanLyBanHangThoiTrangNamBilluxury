package system;

import org.junit.jupiter.api.*;
import javax.swing.*;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

/** Cross-screen workflow: invoice UI -> inventory/customer SQL -> revenue UI. */
class EndToEndST {
    HoaDonST sale;
    @BeforeAll static void start() throws Exception {HoaDonST.start();}
    @AfterAll static void stop() throws Exception {HoaDonST.stop();}
    @BeforeEach void setup() throws Exception {sale=new HoaDonST();sale.setup();}
    @AfterEach void cleanup() throws Exception {if(sale!=null)sale.cleanup();}
    DoanhThuST.Totals baseline(LocalDate d) throws Exception {return DoanhThuST.expected(d,d).getOrDefault(d,DoanhThuST.ZERO);}
    void delta(LocalDate d,DoanhThuST.Totals before,int invoices,int qty,double gross,double net,String code) throws Exception {
        var after=baseline(d);assertEquals(before.invoices()+invoices,after.invoices());assertEquals(before.qty()+qty,after.qty());assertTrue(Math.abs(before.gross()+gross-after.gross())<0.01);assertTrue(Math.abs(before.net()+net-after.net())<0.01);
        DoanhThuST revenue=new DoanhThuST();revenue.open(HoaDonST.main);revenue.filter(d,d);revenue.verify(d,d,code,HoaDonST.main);
    }
    @Test @DisplayName("ST-E2E-01 | Pending sale then payment updates inventory, loyalty and revenue") void tc01() throws Exception {
        LocalDate d=DoanhThuST.today();var before=baseline(d);sale.save(2,"ST-E2E-01-reserve");delta(d,before,0,0,0,0,"ST-E2E-01-pending-revenue");SystemUI.click(HoaDonST.main,"QUẢN LÝ HÓA ĐƠN");SystemUI.settled();sale.pay(2,false,"ST-E2E-01-pay");sale.stock(8);sale.points(70);delta(d,before,1,2,200000,200000,"ST-E2E-01-paid-revenue");
    }
    @Test @DisplayName("ST-E2E-02 | Paid sale then partial return updates inventory and revenue") void tc02() throws Exception {
        LocalDate d=DoanhThuST.today();var before=baseline(d);sale.save(3,"ST-E2E-02-reserve");sale.pay(3,false,"ST-E2E-02-pay");delta(d,before,1,3,300000,300000,"ST-E2E-02-before-return");SystemUI.click(HoaDonST.main,"QUẢN LÝ HÓA ĐƠN");SystemUI.settled();JDialog form=sale.returnForm("ST-E2E-02");sale.returnQty(form,1,false);sale.close("ST-E2E-02-return","Thành công","Trả hàng một phần thành công.");sale.checkReturn(true);delta(d,before,1,2,200000,200000,"ST-E2E-02-after-return");
    }
}
