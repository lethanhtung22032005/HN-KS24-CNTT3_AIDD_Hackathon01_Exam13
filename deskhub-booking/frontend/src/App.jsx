import { useEffect, useState } from "react";
import {
  checkInBooking,
  checkOutBooking,
  createBooking,
  extendBooking,
  fetchBookingExtensions,
  fetchBookings,
  fetchHealth,
  fetchMonthlyReport,
  fetchZones,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  zoneId: "1",
  customerName: "",
  startDate: "2026-12-20",
  endDate: "2026-12-21",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  ACTIVE: "Đang ngồi",
  COMPLETED: "Đã trả chỗ",
  CANCELLED: "Đã huỷ",
};

const ZONE_TYPE_LABELS = {
  OPEN: "Khu mở",
  QUIET: "Khu yên tĩnh",
  PRIVATE: "Phòng riêng",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", zoneType: "", q: "" });
  const [banner, setBanner] = useState(null);
  const [extendingBooking, setExtendingBooking] = useState(null);
  const [extraDaysInput, setExtraDaysInput] = useState("1");
  const [checkingOutBooking, setCheckingOutBooking] = useState(null);
  const [cardReturned, setCardReturned] = useState(true);
  const [historyState, setHistoryState] = useState(null);
  const [reportMonth, setReportMonth] = useState("2026-11");
  const [monthlyReport, setMonthlyReport] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchZones()
      .then((data) => setZones(data.zones))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleCheckIn(bookingId) {
    try {
      const data = await checkInBooking(bookingId);
      setBanner({ type: "ok", text: `Đã check-in đơn #${data.booking.id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openExtendBox(booking) {
    setExtendingBooking(booking);
    setExtraDaysInput("1");
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendingBooking) return;
    try {
      const data = await extendBooking(extendingBooking.id, extraDaysInput);
      setBanner({
        type: "ok",
        text: `Đã gia hạn đơn #${data.booking.id} (phí lần này: ${money(data.fee)})`,
      });
      setExtendingBooking(null);
      setHistoryState({ booking: data.booking, history: data.history || [] });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(booking) {
    try {
      const data = await fetchBookingExtensions(booking.id);
      setHistoryState({ booking, history: data.history || [] });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openCheckOutBox(booking) {
    setCheckingOutBooking(booking);
    setCardReturned(true);
  }

  async function handleCheckOutSubmit(event) {
    event.preventDefault();
    if (!checkingOutBooking) return;
    try {
      const data = await checkOutBooking(checkingOutBooking.id, cardReturned);
      const b = data.booking;
      const summary = b.extraCharge > 0
        ? `khách nộp thêm ${money(b.extraCharge)}`
        : `hoàn cọc ${money(b.refundAmount)}`;
      setBanner({ type: "ok", text: `Đã trả chỗ đơn #${b.id}: ${summary}` });
      setCheckingOutBooking(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleLoadReport(event) {
    event.preventDefault();
    try {
      const data = await fetchMonthlyReport(reportMonth);
      setMonthlyReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.zoneId} onChange={(e) => setForm({ ...form, zoneId: e.target.value })}>
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({money(zone.dailyRate)}/ngày, {zone.seatCount} chỗ)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <label>
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.zoneType} onChange={(e) => changeFilter("zoneType", e.target.value)}>
            <option value="">Tất cả loại khu</option>
            {Object.entries(ZONE_TYPE_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <input placeholder="Tìm tên khách" value={filters.q} onChange={(e) => changeFilter("q", e.target.value)} />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Khu</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê</th><th>Cọc</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.zone?.name}</td>
                <td>{booking.customerName}</td>
                <td>{booking.startDate} → {booking.endDate}</td>
                <td>{money(booking.bookingFee + booking.extensionFee)}</td>
                <td>{money(booking.deposit)}</td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td className="actions-cell">
                  {booking.status === "RESERVED" && (
                    <button type="button" onClick={() => handleCheckIn(booking.id)}>
                      Check-in
                    </button>
                  )}
                  {(booking.status === "RESERVED" || booking.status === "ACTIVE") && (
                    <button type="button" className="secondary" onClick={() => openExtendBox(booking)}>
                      Gia hạn
                    </button>
                  )}
                  {booking.status === "ACTIVE" && (
                    <button type="button" onClick={() => openCheckOutBox(booking)}>
                      Trả chỗ
                    </button>
                  )}
                  <button type="button" className="secondary" onClick={() => handleViewHistory(booking)}>
                    Lịch sử
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {extendingBooking && (
        <div className="card sub-panel">
          <h3>
            Gia hạn đơn #{extendingBooking.id} ({extendingBooking.customerName})
          </h3>
          <form className="inline-form" onSubmit={handleExtendSubmit}>
            <label>
              Số ngày thêm (1-10){" "}
              <input
                type="number"
                min="1"
                max="10"
                step="1"
                value={extraDaysInput}
                onChange={(e) => setExtraDaysInput(e.target.value)}
              />
            </label>
            <button type="submit">Xác nhận gia hạn</button>
            <button type="button" className="secondary" onClick={() => setExtendingBooking(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {checkingOutBooking && (
        <div className="card sub-panel">
          <h3>
            Trả chỗ đơn #{checkingOutBooking.id} ({checkingOutBooking.customerName})
          </h3>
          <form className="inline-form" onSubmit={handleCheckOutSubmit}>
            <label className="checkbox-label">
              <input
                type="checkbox"
                checked={cardReturned}
                onChange={(e) => setCardReturned(e.target.checked)}
              />
              Khách đã trả thẻ
            </label>
            <button type="submit">Xác nhận</button>
            <button type="button" className="secondary" onClick={() => setCheckingOutBooking(null)}>
              Huỷ
            </button>
          </form>
        </div>
      )}

      {historyState && (
        <div className="card sub-panel">
          <div className="panel-header">
            <h3>
              Lịch sử gia hạn đơn #{historyState.booking.id} ({historyState.booking.customerName})
            </h3>
            <button type="button" className="secondary" onClick={() => setHistoryState(null)}>
              Đóng
            </button>
          </div>
          {historyState.history.length === 0 ? (
            <div className="meta">Chưa có lần gia hạn nào.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th>
                  <th>Kết thúc cũ</th>
                  <th>Kết thúc mới</th>
                  <th>Số ngày thêm</th>
                  <th>Phí</th>
                  <th>Ngày gia hạn</th>
                </tr>
              </thead>
              <tbody>
                {historyState.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.oldEndDate}</td>
                    <td>{item.newEndDate}</td>
                    <td>{item.extraDays}</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.extendedOn}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card sub-panel">
        <h3>Báo cáo tháng theo loại khu</h3>
        <form className="inline-form report-form" onSubmit={handleLoadReport}>
          <label>
            Tháng{" "}
            <input
              type="month"
              value={reportMonth}
              onChange={(e) => setReportMonth(e.target.value)}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {monthlyReport && (
          <table>
            <thead>
              <tr>
                <th>Loại khu</th>
                <th>Số đơn</th>
                <th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {monthlyReport.groups.map((group) => (
                <tr key={group.zoneType}>
                  <td>{ZONE_TYPE_LABELS[group.zoneType] || group.zoneType}</td>
                  <td>{group.bookingCount}</td>
                  <td>{money(group.revenue)}</td>
                </tr>
              ))}
              <tr className="total-row">
                <td>Tổng</td>
                <td>{monthlyReport.totalBookings}</td>
                <td>{money(monthlyReport.totalRevenue)}</td>
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
