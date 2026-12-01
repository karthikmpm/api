const API_BASE = process.env.REACT_APP_API_BASE_URL || '';
let accessTokenProvider = null;

export function configureAttendanceTokenProvider(provider) {
  if (provider !== null && typeof provider !== 'function') {
    throw new TypeError('Attendance token provider must be a function or null');
  }
  accessTokenProvider = provider;
}

function buildQuery(params) {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '' && value !== 'All') {
      search.set(key, String(value));
    }
  });
  return search.toString();
}

async function fetchAttendance(path, params, accept) {
  const qs = buildQuery(params);
  const url = `${API_BASE}${path}${qs ? `?${qs}` : ''}`;
  const headers = { Accept: accept };
  if (accessTokenProvider) {
    const token = await accessTokenProvider();
    if (token) headers.Authorization = `Bearer ${token}`;
  }
  const response = await fetch(url, {
    credentials: 'same-origin',
    headers,
  });
  if (!response.ok) {
    const errBody = await response.json().catch(() => ({}));
    throw new Error(errBody.error || `Request failed (${response.status})`);
  }
  return response;
}

async function fetchJson(path, params = {}) {
  const response = await fetchAttendance(path, params, 'application/json');
  return response.json();
}

export function fetchAttendanceLogs(params) {
  return fetchJson('/api/v1/attendance/logs', params);
}

export function fetchDailySummary(params) {
  return fetchJson('/api/v1/attendance/daily-summary', params);
}

export function fetchAttendanceFilters() {
  return fetchJson('/api/v1/attendance/filters');
}

export function getExportCsvUrl(params) {
  const qs = buildQuery(params);
  return `${API_BASE}/api/v1/attendance/logs/export${qs ? `?${qs}` : ''}`;
}

export async function downloadAttendanceCsv(params) {
  const response = await fetchAttendance('/api/v1/attendance/logs/export', params, 'text/csv, application/json');
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement('a');
  link.href = url;
  link.download = 'attendance-logs.csv';
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 0);
}
