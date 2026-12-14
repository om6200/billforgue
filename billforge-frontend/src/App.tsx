import { BrowserRouter, Routes, Route, Navigate, NavLink, Outlet } from 'react-router-dom'
import { AuthProvider, useAuth } from './auth'
import Login from './pages/Login'
import Customers from './pages/Customers'
import Plans from './pages/Plans'
import Subscriptions from './pages/Subscriptions'
import Invoices from './pages/Invoices'

function Layout() {
  const { email, role, logout } = useAuth()
  const link = ({ isActive }: { isActive: boolean }) =>
    `block rounded px-3 py-2 text-sm ${isActive ? 'bg-indigo-50 font-medium text-indigo-700' : 'text-slate-600 hover:bg-slate-100'}`

  return (
    <div className="flex min-h-screen bg-slate-50 text-slate-900">
      <aside className="w-52 shrink-0 border-r border-slate-200 bg-white p-4">
        <h1 className="mb-6 text-lg font-semibold text-indigo-600">BillForge</h1>
        <nav className="space-y-1">
          {['customers', 'plans', 'subscriptions', 'invoices'].map((p) => (
            <NavLink key={p} to={`/${p}`} className={link}>{p[0].toUpperCase() + p.slice(1)}</NavLink>
          ))}
        </nav>
      </aside>
      <div className="min-w-0 flex-1">
        <header className="flex items-center justify-end gap-4 border-b border-slate-200 bg-white px-6 py-3 text-sm">
          <span className="text-slate-500">{email} ({role})</span>
          <button onClick={logout} className="rounded border border-slate-300 px-3 py-1 hover:bg-slate-100">Logout</button>
        </header>
        <main className="p-6"><Outlet /></main>
      </div>
    </div>
  )
}

function Protected() {
  const { loggedIn } = useAuth()
  return loggedIn ? <Layout /> : <Navigate to="/login" replace />
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route element={<Protected />}>
            <Route path="/customers" element={<Customers />} />
            <Route path="/plans" element={<Plans />} />
            <Route path="/subscriptions" element={<Subscriptions />} />
            <Route path="/invoices" element={<Invoices />} />
          </Route>
          <Route path="*" element={<Navigate to="/customers" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  )
}
