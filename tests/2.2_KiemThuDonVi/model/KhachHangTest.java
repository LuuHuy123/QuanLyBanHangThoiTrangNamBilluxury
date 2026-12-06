package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KhachHangTest {
    private KhachHang kh;

    @BeforeEach
    void setUp() {
        kh = new KhachHang("KH-000001", "Nguyen Van An", "0912345678", 100);
    }

    @Test @DisplayName("UT-KH-01 | Điểm mặc định")
    void tc01() {
        assertEquals(0, new KhachHang().getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-02 | Họ tên hợp lệ")
    void tc02() {
        kh.setHoTen("Nguyễn Văn An");
        assertEquals("Nguyễn Văn An", kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-03 | Họ tên null")
    void tc03() {
        assertThrows(IllegalArgumentException.class, () -> kh.setHoTen(null));
        assertEquals("Nguyen Van An", kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-04 | Họ tên rỗng")
    void tc04() {
        assertThrows(IllegalArgumentException.class, () -> kh.setHoTen(""));
        assertEquals("Nguyen Van An", kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-05 | Họ tên 1 ký tự")
    void tc05() {
        assertThrows(IllegalArgumentException.class, () -> kh.setHoTen("A"));
        assertEquals("Nguyen Van An", kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-06 | Họ tên 2 ký tự")
    void tc06() {
        kh.setHoTen("An");
        assertEquals("An", kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-07 | Họ tên 100 ký tự")
    void tc07() {
        String input = "A".repeat(100);
        kh.setHoTen(input);
        assertEquals(input, kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-08 | Họ tên 101 ký tự")
    void tc08() {
        assertThrows(IllegalArgumentException.class, () -> kh.setHoTen("A".repeat(101)));
        assertEquals("Nguyen Van An", kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-09 | Họ tên chứa ký tự đặc biệt")
    void tc09() {
        assertThrows(IllegalArgumentException.class, () -> kh.setHoTen("Nguyễn@An"));
        assertEquals("Nguyen Van An", kh.getHoTen());
    }

    @Test @DisplayName("UT-KH-10 | Thiết lập điểm bằng 0")
    void tc10() {
        kh.setDiemTichLuy(0);
        assertEquals(0, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-11 | Thiết lập điểm âm")
    void tc11() {
        assertThrows(IllegalArgumentException.class, () -> kh.setDiemTichLuy(-1));
        assertEquals(100, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-12 | Cộng điểm hợp lệ")
    void tc12() {
        kh.congDiemTichLuy(50);
        assertEquals(150, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-13 | Cộng 0 điểm")
    void tc13() {
        assertThrows(IllegalArgumentException.class, () -> kh.congDiemTichLuy(0));
        assertEquals(100, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-14 | Cộng điểm âm")
    void tc14() {
        assertThrows(IllegalArgumentException.class, () -> kh.congDiemTichLuy(-1));
        assertEquals(100, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-15 | Trừ điểm hợp lệ")
    void tc15() {
        kh.truDiemTichLuy(30);
        assertEquals(70, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-16 | Trừ toàn bộ điểm")
    void tc16() {
        kh.truDiemTichLuy(100);
        assertEquals(0, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-17 | Trừ vượt điểm hiện có")
    void tc17() {
        assertThrows(IllegalArgumentException.class, () -> kh.truDiemTichLuy(101));
        assertEquals(100, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-18 | Trừ 0 điểm")
    void tc18() {
        assertThrows(IllegalArgumentException.class, () -> kh.truDiemTichLuy(0));
        assertEquals(100, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-19 | Trừ điểm âm")
    void tc19() {
        assertThrows(IllegalArgumentException.class, () -> kh.truDiemTichLuy(-1));
        assertEquals(100, kh.getDiemTichLuy());
    }

    @Test @DisplayName("UT-KH-20 | Cộng điểm gây tràn số nguyên")
    void tc20() {
        // Proposed acceptance criterion: reject overflow and preserve the balance.
        kh.setDiemTichLuy(Integer.MAX_VALUE);
        assertAll(
            () -> assertThrows(IllegalArgumentException.class, () -> kh.congDiemTichLuy(1)),
            () -> assertEquals(Integer.MAX_VALUE, kh.getDiemTichLuy(), "Điểm phải được giữ nguyên nếu cộng điểm bị từ chối")
        );
    }
}
