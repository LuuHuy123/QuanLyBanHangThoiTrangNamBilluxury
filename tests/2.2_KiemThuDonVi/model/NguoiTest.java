package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NguoiTest {
    private KhachHang kh;

    @BeforeEach
    void setUp() {
        kh = new KhachHang("KH-000003", "Nguyen Van An", "0987654321", 0);
    }

    @Test @DisplayName("UT-NG-01 | Tạo mã tự động")
    void tc01() {
        assertTrue(new KhachHang().getMaDinhDanh().matches("KH-[A-Z0-9]{6}"));
    }

    @Test @DisplayName("UT-NG-02 | Mã định danh hợp lệ")
    void tc02() {
        kh.setMaDinhDanh("KH-000001");
        assertEquals("KH-000001", kh.getMaDinhDanh());
    }

    @Test @DisplayName("UT-NG-03 | Chuẩn hóa mã định danh")
    void tc03() {
        kh.setMaDinhDanh(" kh-000001 ");
        assertEquals("KH-000001", kh.getMaDinhDanh());
    }

    @Test @DisplayName("UT-NG-04 | Mã sai tiền tố")
    void tc04() {
        assertThrows(IllegalArgumentException.class, () -> kh.setMaDinhDanh("NV-000001"));
        assertEquals("KH-000003", kh.getMaDinhDanh());
    }

    @Test @DisplayName("UT-NG-05 | Mã định danh null")
    void tc05() {
        assertThrows(IllegalArgumentException.class, () -> kh.setMaDinhDanh(null));
        assertEquals("KH-000003", kh.getMaDinhDanh());
    }

    @Test @DisplayName("UT-NG-06 | Số điện thoại hợp lệ")
    void tc06() {
        kh.setSoDienThoai("0912345678");
        assertEquals("0912345678", kh.getSoDienThoai());
    }

    @Test @DisplayName("UT-NG-07 | Chuẩn hóa số điện thoại")
    void tc07() {
        kh.setSoDienThoai(" 0912345678 ");
        assertEquals("0912345678", kh.getSoDienThoai());
    }

    @Test @DisplayName("UT-NG-08 | Số điện thoại thiếu chữ số")
    void tc08() {
        assertThrows(IllegalArgumentException.class, () -> kh.setSoDienThoai("091234567"));
        assertEquals("0987654321", kh.getSoDienThoai());
    }

    @Test @DisplayName("UT-NG-09 | Số điện thoại thừa chữ số")
    void tc09() {
        assertThrows(IllegalArgumentException.class, () -> kh.setSoDienThoai("09123456789"));
        assertEquals("0987654321", kh.getSoDienThoai());
    }

    @Test @DisplayName("UT-NG-10 | Số điện thoại không bắt đầu bằng 0")
    void tc10() {
        assertThrows(IllegalArgumentException.class, () -> kh.setSoDienThoai("1912345678"));
        assertEquals("0987654321", kh.getSoDienThoai());
    }

    @Test @DisplayName("UT-NG-11 | Địa chỉ null")
    void tc11() {
        kh.setDiaChi("Ha Noi");
        kh.setDiaChi(null);
        assertEquals("", kh.getDiaChi());
    }

    @Test @DisplayName("UT-NG-12 | Địa chỉ 200 ký tự")
    void tc12() {
        String input = "A".repeat(200);
        kh.setDiaChi(input);
        assertEquals(input, kh.getDiaChi());
    }

    @Test @DisplayName("UT-NG-13 | Địa chỉ 201 ký tự")
    void tc13() {
        kh.setDiaChi("Ha Noi");
        assertThrows(IllegalArgumentException.class, () -> kh.setDiaChi("A".repeat(201)));
        assertEquals("Ha Noi", kh.getDiaChi());
    }

    @Test @DisplayName("UT-NG-14 | Hai đối tượng cùng mã")
    void tc14() {
        KhachHang other = new KhachHang("KH-000003", "Tran Van B", "0912345678", 10);
        assertAll(() -> assertEquals(kh, other),
                  () -> assertEquals(kh.hashCode(), other.hashCode()));
    }

    @Test @DisplayName("UT-NG-15 | Hai đối tượng khác mã")
    void tc15() {
        KhachHang other = new KhachHang("KH-000001", "Nguyen Van An", "0987654321", 0);
        assertNotEquals(kh, other);
    }
}
