import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Badge,
  Button,
  Card,
  Form,
  InputGroup,
  Spinner,
  Table
} from 'react-bootstrap';
import { Line } from 'react-chartjs-2';
import {
  CategoryScale,
  Chart as ChartJS,
  Filler,
  LinearScale,
  LineElement,
  PointElement,
  Tooltip
} from 'chart.js';
import {
  FiActivity,
  FiAlertCircle,
  FiArrowUpRight,
  FiBarChart2,
  FiCheckCircle,
  FiChevronDown,
  FiClock,
  FiGlobe,
  FiHeart,
  FiMapPin,
  FiSearch,
  FiShield,
  FiUsers
} from 'react-icons/fi';

ChartJS.register(CategoryScale, LinearScale, PointElement, LineElement, Filler, Tooltip);

const numberFormat = new Intl.NumberFormat('en-IN');
const metricLabels = {
  confirmed: 'Confirmed cases',
  recovered: 'Recoveries',
  deceased: 'Deaths',
  tested: 'Tests'
};

async function fetchJson(url) {
  const response = await fetch(url);
  const payload = await response.json();
  if (!response.ok) {
    throw new Error(payload.error || payload.message || 'The data request failed.');
  }
  return payload;
}

function formatNumber(value) {
  return value === null || value === undefined ? '—' : numberFormat.format(value);
}

function formatDate(value, options = { day: 'numeric', month: 'short', year: 'numeric' }) {
  if (!value) return 'Date unavailable';
  const date = new Date(`${value.slice(0, 10)}T00:00:00`);
  return Number.isNaN(date.getTime()) ? 'Date unavailable' : date.toLocaleDateString('en-IN', options);
}

function IconTile({ children, color }) {
  return <span className={`icon-tile ${color}`}>{children}</span>;
}

function Sidebar() {
  const links = [
    { href: '#overview', icon: <FiActivity />, label: 'Overview' },
    { href: '#trends', icon: <FiBarChart2 />, label: 'Case trends' },
    { href: '#states', icon: <FiMapPin />, label: 'State overview' },
    { href: '#world', icon: <FiGlobe />, label: 'World data' }
  ];

  return (
    <aside className="sidebar">
      <a className="brand" href="#overview" aria-label="Pulse dashboard">
        <span className="brand-mark"><FiActivity /></span>
        <span>pulse<span className="brand-period">.</span></span>
      </a>
      <div className="sidebar-label">WORKSPACE</div>
      <nav className="sidebar-nav" aria-label="Dashboard navigation">
        {links.map((link, index) => (
          <a className={`sidebar-link${index === 0 ? ' selected' : ''}`} href={link.href} key={link.href}>
            {link.icon}<span>{link.label}</span>
          </a>
        ))}
      </nav>
      <div className="sidebar-source">
        <span className="source-icon"><FiShield /></span>
        <div>
          <strong>About this data</strong>
          <p>Historical public health data from COVID19India.org.</p>
        </div>
      </div>
      <div className="sidebar-footer"><span className="live-dot" /> India · Public dataset</div>
    </aside>
  );
}

function StatCard({ title, value, note, icon, tone }) {
  return (
    <Card className={`stat-card stat-${tone} h-100`}>
      <Card.Body>
        <div className="stat-topline">
          <span className="stat-title">{title}</span>
          <IconTile color={tone}>{icon}</IconTile>
        </div>
        <div className="stat-number">{formatNumber(value)}</div>
        <div className="stat-note"><span className={`stat-dot ${tone}`} />{note}</div>
        <span className={`stat-orbit ${tone}`} />
      </Card.Body>
    </Card>
  );
}

function VaccinationCard({ totals }) {
  const first = totals?.vaccinated1;
  const second = totals?.vaccinated2;
  const total = first == null || second == null ? null : first + second;
  const firstPercent = total ? Math.round((first / total) * 100) : 0;
  const secondPercent = total ? Math.round((second / total) * 100) : 0;

  return (
    <Card className="surface-card vaccine-card h-100">
      <Card.Body>
        <div className="section-title-row">
          <div>
            <h2>Vaccinations</h2>
            <p>Doses administered nationally</p>
          </div>
          <IconTile color="blue"><FiHeart /></IconTile>
        </div>
        <div className="vaccine-total">{formatNumber(total)}</div>
        <div className="vaccine-subtitle">Total doses recorded</div>
        <div className="vaccine-line">
          <span><i className="dose-dot first" />First dose</span>
          <strong>{formatNumber(first)}</strong>
        </div>
        <div className="progress vaccine-progress" role="progressbar" aria-label="First doses share" aria-valuenow={firstPercent} aria-valuemin="0" aria-valuemax="100">
          <div className="progress-bar first-dose" style={{ width: `${firstPercent}%` }} />
        </div>
        <div className="vaccine-line second-dose-line">
          <span><i className="dose-dot second" />Second dose</span>
          <strong>{formatNumber(second)}</strong>
        </div>
        <div className="progress vaccine-progress" role="progressbar" aria-label="Second doses share" aria-valuenow={secondPercent} aria-valuemin="0" aria-valuemax="100">
          <div className="progress-bar second-dose" style={{ width: `${secondPercent}%` }} />
        </div>
        <div className="vaccine-footnote">Source records are historical and may not reflect current totals.</div>
      </Card.Body>
    </Card>
  );
}

function TrendsCard({ states, stateCode, setStateCode }) {
  const [metric, setMetric] = useState('confirmed');
  const [days, setDays] = useState('30');
  const [points, setPoints] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const selectedState = states.find((state) => state.code === stateCode);
  const stateName = stateCode === 'TT' ? 'India' : (selectedState?.name || stateCode);

  const loadTrend = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchJson(
        `/api/timeseries?state=${encodeURIComponent(stateCode)}&metric=${encodeURIComponent(metric)}&days=${encodeURIComponent(days)}`
      );
      setPoints(data);
    } catch (requestError) {
      setPoints([]);
      setError(requestError.message);
    } finally {
      setLoading(false);
    }
  }, [days, metric, stateCode]);

  useEffect(() => {
    loadTrend();
  }, [loadTrend]);

  const chartData = useMemo(() => ({
    labels: points.map((point) => formatDate(point.date, { day: 'numeric', month: 'short' })),
    datasets: [{
      label: metricLabels[metric],
      data: points.map((point) => point.value),
      borderColor: '#5479ee',
      backgroundColor: (context) => {
        const { chart } = context;
        const area = chart.chartArea;
        if (!area) return 'rgba(84, 121, 238, .12)';
        const gradient = chart.ctx.createLinearGradient(0, area.top, 0, area.bottom);
        gradient.addColorStop(0, 'rgba(84, 121, 238, .22)');
        gradient.addColorStop(1, 'rgba(84, 121, 238, .01)');
        return gradient;
      },
      borderWidth: 2.5,
      fill: true,
      tension: .35,
      pointRadius: points.length > 35 ? 0 : 2,
      pointHoverRadius: 5,
      pointBackgroundColor: '#fff',
      pointBorderColor: '#5479ee',
      pointBorderWidth: 2
    }]
  }), [metric, points]);

  const chartOptions = useMemo(() => ({
    responsive: true,
    maintainAspectRatio: false,
    interaction: { intersect: false, mode: 'index' },
    plugins: {
      legend: { display: false },
      tooltip: {
        backgroundColor: '#1e2b43',
        padding: 11,
        displayColors: false,
        callbacks: { label: (context) => formatNumber(context.parsed.y) }
      }
    },
    scales: {
      x: {
        grid: { display: false },
        border: { display: false },
        ticks: { color: '#98a3b5', maxTicksLimit: 6, maxRotation: 0, font: { size: 10 } }
      },
      y: {
        beginAtZero: true,
        border: { display: false },
        grid: { color: '#edf1f6', drawTicks: false },
        ticks: {
          color: '#98a3b5',
          padding: 10,
          maxTicksLimit: 5,
          font: { size: 10 },
          callback: (value) => compactNumber(value)
        }
      }
    }
  }), []);

  return (
    <Card className="surface-card trend-card h-100" id="trends">
      <Card.Body>
        <div className="section-title-row trend-title-row">
          <div>
            <div className="section-kicker">EPIDEMIC CURVE</div>
            <h2>Case trends</h2>
            <p>Daily reported numbers over time</p>
          </div>
          <div className="trend-filters">
            <Form.Select aria-label="Choose state or union territory" value={stateCode} onChange={(event) => setStateCode(event.target.value)}>
              <option value="TT">India</option>
              {states.map((state) => <option value={state.code} key={state.code}>{state.name}</option>)}
            </Form.Select>
            <Form.Select aria-label="Choose metric" value={metric} onChange={(event) => setMetric(event.target.value)}>
              {Object.entries(metricLabels).map(([value, label]) => <option value={value} key={value}>{label}</option>)}
            </Form.Select>
            <Form.Select aria-label="Choose time range" value={days} onChange={(event) => setDays(event.target.value)}>
              <option value="30">30 days</option>
              <option value="90">90 days</option>
              <option value="180">180 days</option>
            </Form.Select>
          </div>
        </div>
        <div className="chart-caption">
          <span className="chart-legend"><i />Daily {metricLabels[metric].toLowerCase()}</span>
          <Badge bg="light" text="primary" pill>{stateName}</Badge>
        </div>
        <div className="chart-area">
          {loading && (
            <div className="chart-loading">
              <Spinner animation="border" size="sm" role="status" />
              <span>Loading trend data…</span>
            </div>
          )}
          {!loading && error && (
            <div className="chart-message">
              <FiAlertCircle />
              <span>{error}</span>
            </div>
          )}
          {!loading && !error && !points.length && (
            <div className="chart-message">No trend data available for this period.</div>
          )}
          {!loading && !error && points.length > 0 && <Line data={chartData} options={chartOptions} />}
        </div>
        <div className="chart-foot">
          <span>{points.length ? formatDate(points[0].date, { day: 'numeric', month: 'short', year: '2-digit' }) : '—'}</span>
          <span>Daily reported</span>
          <span>{points.length ? formatDate(points[points.length - 1].date, { day: 'numeric', month: 'short', year: '2-digit' }) : '—'}</span>
        </div>
      </Card.Body>
    </Card>
  );
}

function compactNumber(value) {
  const number = Number(value);
  if (Math.abs(number) >= 10000000) return `${(number / 10000000).toFixed(1)}Cr`;
  if (Math.abs(number) >= 100000) return `${(number / 100000).toFixed(1)}L`;
  if (Math.abs(number) >= 1000) return `${(number / 1000).toFixed(0)}k`;
  return numberFormat.format(number);
}

function StateTable({ states, onSelectState, selectedState, search, setSearch }) {
  const filteredStates = states.filter((state) => state.name.toLocaleLowerCase().includes(search.trim().toLocaleLowerCase()));

  return (
    <Card className="surface-card states-card" id="states">
      <Card.Body className="p-0">
        <div className="states-header">
          <div>
            <div className="section-kicker">REGIONAL BREAKDOWN</div>
            <h2>State overview</h2>
            <p>Select a state to view its trend.</p>
          </div>
          <InputGroup className="state-search">
            <InputGroup.Text><FiSearch /></InputGroup.Text>
            <Form.Control
              aria-label="Search states and union territories"
              placeholder="Search states"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
          </InputGroup>
        </div>
        <div className="table-responsive">
          <Table hover className="state-table mb-0 align-middle">
            <thead>
              <tr><th>STATE / UT</th><th>TOTAL CASES</th><th>ACTIVE</th><th>RECOVERED</th><th>DECEASED</th><th>NEW CASES</th></tr>
            </thead>
            <tbody>
              {filteredStates.map((state) => (
                <tr
                  className={selectedState === state.code ? 'selected-state' : ''}
                  key={state.code}
                >
                  <td>
                    <button className="state-name-button" type="button" onClick={() => onSelectState(state.code)}>
                      <span className="state-monogram">{state.code.slice(0, 2)}</span>
                      {state.name}
                    </button>
                  </td>
                  <td>{formatNumber(state.totals?.confirmed)}</td>
                  <td>{formatNumber(state.totals?.active)}</td>
                  <td>{formatNumber(state.totals?.recovered)}</td>
                  <td>{formatNumber(state.totals?.deceased)}</td>
                  <td><span className={`new-case-value${state.dailyConfirmed > 0 ? ' has-new-cases' : ''}`}>{formatNumber(state.dailyConfirmed)}</span></td>
                </tr>
              ))}
              {!filteredStates.length && (
                <tr><td className="empty-row" colSpan="6">No states match your search.</td></tr>
              )}
            </tbody>
          </Table>
        </div>
        <div className="states-footer">
          <span>{numberFormat.format(filteredStates.length)} states and union territories</span>
          <span>Source: COVID19India.org</span>
        </div>
      </Card.Body>
    </Card>
  );
}

function WorldSnapshot() {
  const [world, setWorld] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  async function loadWorld() {
    setLoading(true);
    setError('');
    try {
      setWorld(await fetchJson('/api/world'));
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setLoading(false);
    }
  }

  const metrics = [
    ['Total cases', world?.totalCases],
    ['Total deaths', world?.totalDeaths],
    ['Tests', world?.totalTests],
    ['Vaccinations', world?.totalVaccinations],
    ['People vaccinated', world?.peopleVaccinated],
    ['Fully vaccinated', world?.peopleFullyVaccinated]
  ];

  return (
    <Card className="surface-card world-card" id="world">
      <Card.Body>
        <div className="section-title-row">
          <div>
            <div className="section-kicker">GLOBAL CONTEXT</div>
            <h2>Worldwide snapshot</h2>
            <p>Global totals from Our World in Data</p>
          </div>
          <Button className="world-button" onClick={loadWorld} disabled={loading}>
            {loading ? <><Spinner size="sm" className="me-2" />Loading</> : <>{world ? 'Refresh data' : 'Load world data'} <FiArrowUpRight /></>}
          </Button>
        </div>
        {error && <Alert variant="warning" className="world-alert mb-0 mt-3">{error}</Alert>}
        {!world && !error && <div className="world-placeholder"><FiGlobe /><span>The global feed is large. It loads only when requested and is cached for 30 minutes.</span></div>}
        {world && (
          <>
            <div className="world-metrics">
              {metrics.map(([label, value]) => (
                <div className="world-metric" key={label}>
                  <span>{label}</span>
                  <strong>{formatNumber(value)}</strong>
                </div>
              ))}
            </div>
            <div className="world-date">Latest global record: {formatDate(world.dataDate)}</div>
          </>
        )}
      </Card.Body>
    </Card>
  );
}

export default function App() {
  const [dashboard, setDashboard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedState, setSelectedState] = useState('TT');
  const [search, setSearch] = useState('');

  useEffect(() => {
    let active = true;
    fetchJson('/api/dashboard')
      .then((data) => {
        if (active) setDashboard(data);
      })
      .catch((requestError) => {
        if (active) setError(requestError.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, []);

  const totals = dashboard?.totals || {};
  const stats = [
    { title: 'TOTAL CONFIRMED', value: totals.confirmed, note: 'Reported cases', tone: 'red', icon: <FiActivity /> },
    { title: 'ACTIVE CASES', value: totals.active, note: 'Currently active cases', tone: 'blue', icon: <FiUsers /> },
    { title: 'RECOVERED', value: totals.recovered, note: 'Total recoveries', tone: 'green', icon: <FiCheckCircle /> },
    { title: 'DECEASED', value: totals.deceased, note: 'Reported deaths', tone: 'slate', icon: <FiHeart /> }
  ];

  return (
    <div className="app-frame">
      <Sidebar />
      <main className="main-content" id="overview">
        <header className="topbar">
          <div className="breadcrumb-line"><span>Analytics</span><span className="breadcrumb-separator">/</span><strong>India overview</strong></div>
          <div className="topbar-meta">
            <span className="dataset-badge"><i />Public dataset</span>
            <span className="india-avatar">IN</span>
          </div>
        </header>

        <div className="dashboard-content">
          <section className="page-heading">
            <div>
              <div className="eyebrow"><span /> PUBLIC HEALTH · INDIA</div>
              <h1>COVID-19 dashboard</h1>
              <p>Clear insights into reported cases, recoveries and vaccinations across India.</p>
            </div>
            <div className="updated-card">
              <span className="updated-icon"><FiClock /></span>
              <span><small>DATA AS OF</small><strong>{formatDate(dashboard?.dataDate)}</strong></span>
            </div>
          </section>

          {error && <Alert variant="danger" className="dashboard-alert">{error}</Alert>}

          {loading ? (
            <div className="page-loading"><Spinner animation="border" variant="primary" /><span>Loading India dashboard…</span></div>
          ) : dashboard && (
            <>
              <section className="stats-grid" aria-label="National statistics">
                {stats.map((stat) => <StatCard key={stat.title} {...stat} />)}
              </section>

              <section className="row g-4 dashboard-panels">
                <div className="col-12 col-xl-8">
                  <TrendsCard states={dashboard.states || []} stateCode={selectedState} setStateCode={setSelectedState} />
                </div>
                <div className="col-12 col-xl-4"><VaccinationCard totals={totals} /></div>
              </section>

              <section className="dashboard-section">
                <StateTable
                  states={dashboard.states || []}
                  selectedState={selectedState}
                  onSelectState={(code) => {
                    setSelectedState(code);
                    document.getElementById('trends')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
                  }}
                  search={search}
                  setSearch={setSearch}
                />
              </section>

              <section className="dashboard-section"><WorldSnapshot /></section>
            </>
          )}

          <footer className="page-footer">
            <span>For public awareness only. Not intended for medical decisions.</span>
            <a href="https://data.covid19india.org/" target="_blank" rel="noreferrer">View India data source <FiArrowUpRight /></a>
          </footer>
        </div>
      </main>
    </div>
  );
}
