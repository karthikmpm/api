import React, { useEffect, useState } from 'react';
import {
  fetchAttendanceFilters,
  fetchAttendanceLogs,
  fetchDailySummary,
  downloadAttendanceCsv,
} from './attendanceApi';

function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  });
}

function todayIso() {
  const parts = new Intl.DateTimeFormat('en', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(new Date());
  const date = Object.fromEntries(parts.map(({ type, value }) => [type, value]));
  return `${date.year}-${date.month}-${date.day}`;
}

export default function AttendancePage() {
  const [activeTab, setActiveTab] = useState('logs'); // 'logs' | 'summary'
  const [filters, setFilters] = useState({
    fromDate: todayIso(),
    toDate: todayIso(),
    device: 'All',
    verifyMode: 'All',
    employeeCode: '',
    sortBy: 'logDateTime',
    sortOrder: 'desc',
    page: 0,
    size: 100,
  });
  const [options, setOptions] = useState({ devices: [], verifyModes: [] });
  const [data, setData] = useState({ items: [], page: 0, totalElements: 0, totalPages: 0 });
  const [loading, setLoading] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    fetchAttendanceFilters()
      .then(setOptions)
      .catch(() => {
        // Non-fatal: dropdowns simply show "All" until data arrives
      });
  }, []);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');

    const loader = activeTab === 'logs' ? fetchAttendanceLogs : fetchDailySummary;
    loader(filters)
      .then((res) => {
        if (!cancelled) setData(res);
      })
      .catch((err) => {
        if (!cancelled) setError(err.message || 'Failed to load attendance data');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [activeTab, filters]);

  const updateFilter = (field, value) => {
    setFilters((prev) => ({
      ...prev,
      [field]: value,
      page: field === 'page' ? value : 0,
    }));
  };

  const switchTab = (tab) => {
    setActiveTab(tab);
    setFilters((prev) => ({ ...prev, page: 0 }));
  };

  const exportCsv = async () => {
    setExportError('');
    setExporting(true);
    try {
      await downloadAttendanceCsv(filters);
    } catch (err) {
      setExportError(err.message || 'Failed to export attendance logs');
    } finally {
      setExporting(false);
    }
  };

  return (
    <div style={{ padding: 20, fontFamily: 'sans-serif' }}>
      <h2>Attendance Sheet</h2>

      <div style={{ display: 'flex', gap: 8, marginBottom: 16 }}>
        <button
          type="button"
          onClick={() => switchTab('logs')}
          style={{ fontWeight: activeTab === 'logs' ? 'bold' : 'normal' }}
        >
          Device Logs List
        </button>
        <button
          type="button"
          onClick={() => switchTab('summary')}
          style={{ fontWeight: activeTab === 'summary' ? 'bold' : 'normal' }}
        >
          Daily In/Out Summary
        </button>
      </div>

      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 12, marginBottom: 16, alignItems: 'end' }}>
        <label>
          Device{' '}
          <select value={filters.device} onChange={(e) => updateFilter('device', e.target.value)}>
            <option value="All">All</option>
            {options.devices.map((d) => (
              <option key={d} value={d}>{d}</option>
            ))}
          </select>
        </label>

        <label>
          From{' '}
          <input
            type="date"
            value={filters.fromDate}
            onChange={(e) => updateFilter('fromDate', e.target.value)}
          />
        </label>

        <label>
          To{' '}
          <input
            type="date"
            value={filters.toDate}
            onChange={(e) => updateFilter('toDate', e.target.value)}
          />
        </label>

        {activeTab === 'logs' && (
          <label>
            Verify Mode{' '}
            <select
              value={filters.verifyMode}
              onChange={(e) => updateFilter('verifyMode', e.target.value)}
            >
              <option value="All">All</option>
              {options.verifyModes.map((m) => (
                <option key={m} value={m}>{m}</option>
              ))}
            </select>
          </label>
        )}

        <label>
          User Id{' '}
          <input
            type="text"
            placeholder="Search Employee Code"
            value={filters.employeeCode}
            onChange={(e) => updateFilter('employeeCode', e.target.value)}
          />
        </label>

        {activeTab === 'logs' && (
          <button type="button" onClick={exportCsv} disabled={exporting}>
            {exporting ? 'Exporting…' : 'Export CSV'}
          </button>
        )}
      </div>
      {activeTab === 'logs' && exportError && <p role="alert">{exportError}</p>}

      {error && <div style={{ color: '#b91c1c', marginBottom: 12 }}>{error}</div>}
      {loading && <div style={{ marginBottom: 12 }}>Loading...</div>}

      {activeTab === 'logs' ? (
        <table border="1" cellPadding="6" cellSpacing="0" width="100%">
          <thead>
            <tr>
              <th>Download Date</th>
              <th>User Id</th>
              <th>User Name</th>
              <th>Log Date</th>
              <th>Device Name</th>
              <th>Serial No</th>
              <th>Att State</th>
              <th>Verify Mode</th>
            </tr>
          </thead>
          <tbody>
            {data.items.length === 0 ? (
              <tr><td colSpan="8" align="center">No logs found</td></tr>
            ) : (
              data.items.map((row) => (
                <tr key={row.id}>
                  <td>{formatDateTime(row.downloadDateTime)}</td>
                  <td>{row.employeeCode}</td>
                  <td>{row.userName}</td>
                  <td>{formatDateTime(row.logDateTime)}</td>
                  <td>{row.deviceName || '—'}</td>
                  <td>{row.serialNumber || '—'}</td>
                  <td>{row.attState}</td>
                  <td>{row.verifyMode || '—'}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      ) : (
        <table border="1" cellPadding="6" cellSpacing="0" width="100%">
          <thead>
            <tr>
              <th>Date</th>
              <th>User Id</th>
              <th>User Name</th>
              <th>Device</th>
              <th>First In</th>
              <th>Last Out</th>
              <th>Total Punches</th>
              <th>Working Hours</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {data.items.length === 0 ? (
              <tr><td colSpan="9" align="center">No attendance records found</td></tr>
            ) : (
              data.items.map((row) => (
                <tr key={`${row.attendanceDate}-${row.employeeCode}`}>
                  <td>{row.attendanceDate}</td>
                  <td>{row.employeeCode}</td>
                  <td>{row.userName}</td>
                  <td>{row.deviceName || '—'}</td>
                  <td>{formatDateTime(row.firstIn)}</td>
                  <td>{formatDateTime(row.lastOut)}</td>
                  <td>{row.totalPunches}</td>
                  <td>{row.workingHoursFormatted}</td>
                  <td>{row.status}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      )}

      <div style={{ display: 'flex', gap: 12, alignItems: 'center', marginTop: 12 }}>
        <button
          type="button"
          disabled={data.page <= 0}
          onClick={() => updateFilter('page', data.page - 1)}
        >
          Previous
        </button>
        <span>
          Page {data.totalPages === 0 ? 0 : data.page + 1} of {data.totalPages} ({data.totalElements} records)
        </span>
        <button
          type="button"
          disabled={data.page + 1 >= data.totalPages}
          onClick={() => updateFilter('page', data.page + 1)}
        >
          Next
        </button>
      </div>
    </div>
  );
}
