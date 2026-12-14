import { useCallback, useEffect, useState, type ReactNode } from 'react'
import api from './api'

export type Row = Record<string, any>

export const input = 'w-full rounded border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none'
export const btn = 'rounded bg-indigo-600 px-3 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-50'
export const btn2 = 'rounded border border-slate-300 px-3 py-1.5 text-sm text-slate-700 hover:bg-slate-100 disabled:opacity-50'
export const th = 'px-4 py-2 text-left text-xs font-medium text-slate-500'
export const td = 'px-4 py-3 text-sm'

export const money = (n: number, cur = 'INR') => `${cur} ${Number(n).toFixed(2)}`
export const day = (s?: string) => (s ? new Date(s).toLocaleDateString() : '-')

export function errMsg(e: any): string {
  const d = e?.response?.data
  if (d?.fieldErrors?.length) return d.fieldErrors.join(', ')
  return d?.message ?? 'Something went wrong. Check that the backend is running.'
}

const colors: Record<string, string> = {
  TRIAL: 'bg-blue-100 text-blue-700', ACTIVE: 'bg-green-100 text-green-700',
  PAST_DUE: 'bg-amber-100 text-amber-700', CANCELLED: 'bg-slate-200 text-slate-600',
  PAID: 'bg-green-100 text-green-700', OPEN: 'bg-blue-100 text-blue-700', FAILED: 'bg-red-100 text-red-700',
}
export const Badge = ({ s }: { s: string }) => (
  <span className={`rounded px-2 py-0.5 text-xs font-medium ${colors[s] ?? 'bg-slate-100'}`}>{s}</span>
)

export function PageHeader({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
      <h2 className="text-xl font-semibold">{title}</h2>
      <div className="flex items-center gap-2">{children}</div>
    </div>
  )
}

export function Modal({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  return (
    <div className="fixed inset-0 z-10 flex items-center justify-center bg-slate-900/40 p-4" onClick={onClose}>
      <div className="max-h-full w-full max-w-md overflow-auto rounded-lg bg-white p-5 shadow-lg"
           onClick={(e) => e.stopPropagation()}>
        <div className="mb-4 flex items-center justify-between">
          <h3 className="font-semibold">{title}</h3>
          <button onClick={onClose} aria-label="Close" className="text-slate-400 hover:text-slate-700">✕</button>
        </div>
        {children}
      </div>
    </div>
  )
}

export const Field = ({ label, children }: { label: string; children: ReactNode }) => (
  <label className="mb-3 block text-sm">
    <span className="mb-1 block text-slate-600">{label}</span>
    {children}
  </label>
)

export const Table = ({ head, children, empty }: { head: string[]; children: ReactNode; empty?: string }) => (
  <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
    <table className="w-full">
      <thead className="border-b border-slate-200 bg-slate-50">
        <tr>{head.map((h) => <th key={h} className={th}>{h}</th>)}</tr>
      </thead>
      <tbody className="divide-y divide-slate-100">{children}</tbody>
    </table>
    {empty && <p className="p-6 text-center text-sm text-slate-500">{empty}</p>}
  </div>
)

// Loads a list endpoint. Works whether the backend returns a plain array or a page with `content`.
export function useList(path: string) {
  const [rows, setRows] = useState<Row[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const load = useCallback(() => {
    setLoading(true)
    api.get(path)
      .then((r) => { setRows(r.data.content ?? r.data); setError('') })
      .catch((e) => setError(errMsg(e)))
      .finally(() => setLoading(false))
  }, [path])
  useEffect(() => { load() }, [load])
  return { rows, loading, error, reload: load }
}

// Runs a save/delete action, tracking the busy state and error text for a form.
export function useAction() {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function run(fn: () => Promise<unknown>, done: () => void) {
    setBusy(true)
    setError('')
    try { await fn(); done() } catch (e) { setError(errMsg(e)) } finally { setBusy(false) }
  }
  return { busy, error, run }
}

export const Status = ({ loading, error, count }: { loading: boolean; error: string; count: number }) => (
  <>
    {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
    {loading && count === 0 && <p className="text-sm text-slate-500">Loading...</p>}
  </>
)
export { api }
