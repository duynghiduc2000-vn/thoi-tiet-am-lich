package com.mrwind.vn

/**
 * Các nguồn (mô hình dự báo) thời tiết có thể chọn. Tất cả đều lấy qua Open-Meteo, miễn phí, không cần khóa API,
 * cùng định dạng dữ liệu nên đổi nguồn chỉ là đổi tham số `models` khi gọi.
 *
 * id rỗng = để Open-Meteo tự chọn mô hình tốt nhất cho vị trí (hành vi cũ của app).
 */
enum class WeatherModel(
    val id: String,
    val label: String,
    val shortLabel: String,
    val desc: String
) {
    AUTO("", "Tự động (khuyên dùng)", "Tự động", "Open-Meteo tự chọn mô hình tốt nhất cho vị trí của bạn"),
    ECMWF("ecmwf_ifs025", "ECMWF (Châu Âu)", "ECMWF", "Trung tâm dự báo châu Âu, thường được đánh giá chính xác nhất thế giới"),
    GFS("gfs_seamless", "GFS (Mỹ)", "GFS", "Mô hình toàn cầu của NOAA (Hoa Kỳ)"),
    ICON("icon_seamless", "ICON (Đức)", "ICON", "Mô hình của cơ quan khí tượng Đức (DWD)"),
    JMA("jma_seamless", "JMA (Nhật Bản)", "JMA", "Cơ quan khí tượng Nhật Bản, mạnh ở khu vực châu Á"),
    GEM("gem_seamless", "GEM (Canada)", "GEM", "Mô hình toàn cầu của Canada"),
    CMA("cma_grapes_global", "CMA (Trung Quốc)", "CMA", "Cơ quan khí tượng Trung Quốc, gần khu vực Việt Nam");

    companion object {
        fun fromId(id: String?): WeatherModel = values().firstOrNull { it.id == (id ?: "") } ?: AUTO
    }
}
