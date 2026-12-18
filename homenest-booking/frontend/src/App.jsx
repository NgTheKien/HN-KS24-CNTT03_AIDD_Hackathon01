import { useEffect, useState } from "react";
import {
  cancelBooking,
  changeBookingDate,
  changeBookingRoom,
  checkInBooking,
  createBooking,
  fetchBookingDetail,
  fetchBookings,
  fetchDailyReport,
  fetchHealth,
  fetchRooms,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  roomId: "1",
  guestName: "",
  checkInDate: "2026-12-26",
  checkOutDate: "2026-12-27",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đang ở",
  CHECKED_OUT: "Đã trả phòng",
  CANCELLED: "Đã huỷ",
};

const ROOM_TYPE_LABELS = {
  STANDARD: "Tiêu chuẩn",
  DELUXE: "Cao cấp",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [rooms, setRooms] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", minNights: "", date: "" });
  const [banner, setBanner] = useState(null);

  const [reportDate, setReportDate] = useState("2026-12-18");
  const [report, setReport] = useState(null);

  const [changeDateTarget, setChangeDateTarget] = useState(null);
  const [newCheckInDate, setNewCheckInDate] = useState("");

  const [changeRoomTarget, setChangeRoomTarget] = useState(null);
  const [newRoomId, setNewRoomId] = useState("");

  const [historyPanel, setHistoryPanel] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function loadReport(targetDate = reportDate) {
    try {
      const data = await fetchDailyReport(targetDate);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchRooms()
      .then((data) => setRooms(data.rooms))
      .catch((err) => setBanner({ type: "err", text: err.message }));
    loadReport("2026-12-18");
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, roomId: Number(form.roomId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
      await loadReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function handleCheckIn(booking) {
    try {
      await checkInBooking(booking.id);
      setBanner({ type: "ok", text: `Đã nhận phòng cho đơn #${booking.id}` });
      await refreshList();
      await loadReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openChangeDate(booking) {
    setChangeRoomTarget(null);
    setChangeDateTarget(booking);
    setNewCheckInDate(booking.checkInDate);
  }

  async function handleChangeDateSubmit(event) {
    event.preventDefault();
    if (!changeDateTarget) return;
    try {
      const data = await changeBookingDate(changeDateTarget.id, newCheckInDate);
      setBanner({
        type: "ok",
        text: `Đã đổi ngày đơn #${data.booking.id} sang ${data.booking.checkInDate} → ${data.booking.checkOutDate} (Phí lần này: ${money(data.fee)})`,
      });
      setHistoryPanel({ booking: data.booking, history: data.history });
      setChangeDateTarget(null);
      await refreshList();
      await loadReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(booking) {
    try {
      const data = await fetchBookingDetail(booking.id);
      setHistoryPanel(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openChangeRoom(booking) {
    setChangeDateTarget(null);
    setChangeRoomTarget(booking);
    const sameTypeAlternative = rooms.find(
      (r) => r.roomType === booking.room?.roomType && r.id !== booking.room?.id
    );
    setNewRoomId(sameTypeAlternative ? String(sameTypeAlternative.id) : String(booking.room?.id || ""));
  }

  async function handleChangeRoomSubmit(event) {
    event.preventDefault();
    if (!changeRoomTarget) return;
    try {
      const data = await changeBookingRoom(changeRoomTarget.id, newRoomId);
      setBanner({
        type: "ok",
        text: `Đã đổi đơn #${data.booking.id} sang ${data.booking.room?.name} (giữ nguyên giá ${money(data.booking.roomCharge)})`,
      });
      setChangeRoomTarget(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCancel(booking) {
    try {
      const data = await cancelBooking(booking.id);
      setBanner({
        type: "ok",
        text: `Đã huỷ đơn #${data.booking.id} · Phí phạt: ${money(data.booking.cancelFee)} · Hoàn tiền: ${money(data.booking.refundAmount)}`,
      });
      await refreshList();
      await loadReport();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>HomeNest</h1>
      <div className="meta">Quản lý đặt phòng homestay · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Báo cáo theo ngày</h3>
        <div className="filter-row">
          <label>
            Ngày báo cáo{" "}
            <input type="date" value={reportDate} onChange={(e) => setReportDate(e.target.value)} />
          </label>
          <button type="button" onClick={() => loadReport(reportDate)}>
            Xem báo cáo
          </button>
        </div>
        {report && (
          <div className="report-grid">
            <div className="stat-box">
              <div className="stat-label">Phòng có khách</div>
              <div className="stat-value">
                {report.occupiedRooms} / {report.totalRooms}
              </div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Công suất</div>
              <div className="stat-value">{report.occupancyRate}%</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Doanh thu phòng</div>
              <div className="stat-value">{money(report.roomRevenue)}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Tiền phạt huỷ</div>
              <div className="stat-value">{money(report.cancellationPenalty)}</div>
            </div>
          </div>
        )}
      </div>

      <div className="card">
        <h3>Tạo đơn đặt phòng</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.roomId} onChange={(e) => setForm({ ...form, roomId: e.target.value })}>
            {rooms.map((room) => (
              <option key={room.id} value={room.id}>
                {room.name} - {ROOM_TYPE_LABELS[room.roomType]} ({money(room.nightlyRate)}/đêm)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.guestName}
            onChange={(e) => setForm({ ...form, guestName: e.target.value })}
          />
          <span />
          <label>
            Nhận phòng{" "}
            <input
              type="date"
              value={form.checkInDate}
              onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            />
          </label>
          <label>
            Trả phòng{" "}
            <input
              type="date"
              value={form.checkOutDate}
              onChange={(e) => setForm({ ...form, checkOutDate: e.target.value })}
            />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      {changeDateTarget && (
        <div className="card">
          <h3>Đổi ngày nhận phòng — Đơn #{changeDateTarget.id} ({changeDateTarget.guestName})</h3>
          <form className="filter-row" onSubmit={handleChangeDateSubmit}>
            <label>
              Ngày nhận phòng mới{" "}
              <input
                type="date"
                value={newCheckInDate}
                onChange={(e) => setNewCheckInDate(e.target.value)}
                required
              />
            </label>
            <button type="submit">Xác nhận đổi ngày</button>
            <button type="button" className="secondary" onClick={() => setChangeDateTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {changeRoomTarget && (
        <div className="card">
          <h3>
            Đổi phòng cùng hạng — Đơn #{changeRoomTarget.id} ({changeRoomTarget.room?.name} ·{" "}
            {ROOM_TYPE_LABELS[changeRoomTarget.room?.roomType]})
          </h3>
          <form className="filter-row" onSubmit={handleChangeRoomSubmit}>
            <select value={newRoomId} onChange={(e) => setNewRoomId(e.target.value)}>
              {rooms.map((room) => (
                <option key={room.id} value={room.id}>
                  {room.name} - {ROOM_TYPE_LABELS[room.roomType]} ({money(room.nightlyRate)}/đêm)
                </option>
              ))}
            </select>
            <button type="submit">Xác nhận đổi phòng</button>
            <button type="button" className="secondary" onClick={() => setChangeRoomTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {historyPanel && (
        <div className="card">
          <div className="panel-header">
            <h3>
              Lịch sử đổi ngày — Đơn #{historyPanel.booking.id} ({historyPanel.booking.guestName}, đã đổi{" "}
              {historyPanel.booking.changeCount} lần)
            </h3>
            <button type="button" className="secondary" onClick={() => setHistoryPanel(null)}>
              Đóng
            </button>
          </div>
          {historyPanel.history.length === 0 ? (
            <div className="meta">Chưa có bản ghi đổi ngày nào trong cơ sở dữ liệu.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Ngày nhận cũ</th>
                  <th>Ngày nhận mới</th>
                  <th>Báo trước (ngày)</th>
                  <th>Phí đổi</th>
                  <th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyPanel.history.map((item) => (
                  <tr key={item.id}>
                    <td>{item.id}</td>
                    <td>{item.oldCheckInDate}</td>
                    <td>{item.newCheckInDate}</td>
                    <td>{item.noticeDays}</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.changedDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
          <label>
            Số đêm tối thiểu{" "}
            <input
              type="number"
              min="1"
              step="1"
              placeholder="VD: 3"
              style={{ width: 90 }}
              value={filters.minNights}
              onChange={(e) => changeFilter("minNights", e.target.value)}
            />
          </label>
          <label>
            Có khách ở đêm{" "}
            <input
              type="date"
              value={filters.date}
              onChange={(e) => changeFilter("date", e.target.value)}
            />
          </label>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Phòng</th>
              <th>Khách</th>
              <th>Nhận → Trả</th>
              <th>Tiền phòng</th>
              <th>Phí đổi</th>
              <th>Huỷ / Hoàn</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.room?.name}</td>
                <td>{booking.guestName}</td>
                <td>
                  {booking.checkInDate} → {booking.checkOutDate}
                </td>
                <td>{money(booking.roomCharge)}</td>
                <td>
                  {money(booking.changeFee)} ({booking.changeCount} lần)
                </td>
                <td>
                  {booking.status === "CANCELLED"
                    ? `Phạt ${money(booking.cancelFee)} / Hoàn ${money(booking.refundAmount)}`
                    : "-"}
                </td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td>
                  <div className="actions">
                    {booking.status === "BOOKED" && (
                      <>
                        <button type="button" onClick={() => handleCheckIn(booking)}>
                          Nhận phòng
                        </button>
                        <button type="button" className="secondary" onClick={() => openChangeDate(booking)}>
                          Đổi ngày
                        </button>
                        <button type="button" className="danger" onClick={() => handleCancel(booking)}>
                          Huỷ đơn
                        </button>
                      </>
                    )}
                    {(booking.status === "BOOKED" || booking.status === "CHECKED_IN") && (
                      <button type="button" className="secondary" onClick={() => openChangeRoom(booking)}>
                        Đổi phòng
                      </button>
                    )}
                    <button type="button" className="secondary" onClick={() => handleViewHistory(booking)}>
                      Lịch sử
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
