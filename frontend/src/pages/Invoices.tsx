import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '../auth'
import { api, Badge, btn, btn2, day, errMsg, Field, input, Modal, money, PageHeader, Status, Table, td, useAction, useList, type Row } from '../ui'

function Generate({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const subs = useList('/subscriptions?size=100').rows.filter((s) => s.status === 'ACTIVE' || s.status === 'PAST_DUE')
  const [subscriptionId, setSubscriptionId] = useState('')
  const { busy, error, run } = useAction()
  const save = () => run(() => api.post('/invoices/generate', { subscriptionId: Number(subscriptionId) }), onDone)

  return (
    <Modal title="Generate invoice" onClose={onClose}>
      <Field label="Subscription">
        <select className={input} value={subscriptionId} onChange={(e) => setSubscriptionId(e.target.value)}>
          <option value="">Choose a subscription</option>
          {subs.map((s) => <option key={s.id} value={s.id}>{s.customerName} - {s.planName}</option>)}
        </select>
      </Field>
      {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
      <button className={btn} disabled={busy || !subscriptionId} onClick={save}>Generate invoice</button>
    </Modal>
  )
}

function Detail({ id, admin, onClose, onChanged }: { id: number; admin: boolean; onClose: () => void; onChanged: () => void }) {
  const [inv, setInv] = useState<Row | null>(null)
  const [loadError, setLoadError] = useState('')
  const [explanation, setExplanation] = useState('')
  const { busy, error, run } = useAction()
  const load = useCallback(
    () => api.get(`/invoices/${id}`).then((r) => setInv(r.data)).catch((e) => setLoadError(errMsg(e))),
    [id],
  )
  useEffect(() => { load() }, [load])
  const pay = (simulate: 'SUCCESS' | 'FAILURE') =>
    run(() => api.post(`/invoices/${id}/pay`, { simulate }), () => { load(); onChanged() })
  const explain = () =>
    run(async () => { const r = await api.post(`/invoices/${id}/explain`); setExplanation(r.data.explanation) }, () => {})

  return (
    <Modal title={inv ? `Invoice ${inv.number}` : 'Invoice'} onClose={onClose}>
      {loadError && <p className="text-sm text-red-600">{loadError}</p>}
      {inv && (
        <>
          <div className="mb-3 flex items-center justify-between text-sm">
            <span>{inv.customerName}</span><Badge s={inv.status} />
          </div>
          <p className="mb-3 text-xs text-slate-500">{day(inv.periodStart)} to {day(inv.periodEnd)}. Due {day(inv.dueDate)}.</p>
          <table className="mb-3 w-full text-sm">
            <tbody className="divide-y divide-slate-100">
              {(inv.lineItems ?? []).map((l: Row, i: number) => (
                <tr key={i}>
                  <td className="py-2 pr-2">{l.description}</td>
                  <td className="py-2 text-right">{money(l.amount, inv.currency)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="mb-4 space-y-1 border-t border-slate-200 pt-2 text-sm">
            <div className="flex justify-between"><span>Subtotal</span><span>{money(inv.subtotal, inv.currency)}</span></div>
            <div className="flex justify-between"><span>Tax</span><span>{money(inv.tax, inv.currency)}</span></div>
            <div className="flex justify-between font-semibold"><span>Total</span><span>{money(inv.total, inv.currency)}</span></div>
          </div>
          {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
          <button className={`${btn2} mb-3`} disabled={busy} onClick={explain}>
            {busy ? 'Generating explanation...' : 'Explain this invoice'}
          </button>
          {explanation && <p className="mb-3 rounded bg-slate-50 p-3 text-sm text-slate-700">{explanation}</p>}
          {admin && inv.status !== 'PAID' && (
            <div className="flex gap-2">
              <button className={btn} disabled={busy} onClick={() => pay('SUCCESS')}>Pay now (success)</button>
              <button className={btn2} disabled={busy} onClick={() => pay('FAILURE')}>Simulate failure</button>
            </div>
          )}
        </>
      )}
    </Modal>
  )
}

export default function Invoices() {
  const admin = useAuth().role === 'TENANT_ADMIN'
  const [status, setStatus] = useState('')
  const { rows, loading, error, reload } = useList(`/invoices?size=100${status ? `&status=${status}` : ''}`)
  const [generating, setGenerating] = useState(false)
  const [openId, setOpenId] = useState<number | null>(null)

  return (
    <>
      <PageHeader title="Invoices">
        <select className={`${input} w-40`} value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">All statuses</option>
          {['OPEN', 'PAID', 'FAILED'].map((s) => <option key={s}>{s}</option>)}
        </select>
        {admin && <button className={btn} onClick={() => setGenerating(true)}>Generate invoice</button>}
      </PageHeader>
      <Status loading={loading} error={error} count={rows.length} />
      <Table head={['Number', 'Customer', 'Total', 'Status', 'Due', '']}
             empty={!loading && rows.length === 0 ? 'No invoices yet. Generate one from an active subscription.' : undefined}>
        {rows.map((i) => (
          <tr key={i.id}>
            <td className={td}>{i.number}</td>
            <td className={td}>{i.customerName}</td>
            <td className={td}>{money(i.total, i.currency)}</td>
            <td className={td}><Badge s={i.status} /></td>
            <td className={td}>{day(i.dueDate)}</td>
            <td className={`${td} text-right`}><button className={btn2} onClick={() => setOpenId(i.id)}>View</button></td>
          </tr>
        ))}
      </Table>
      {generating && <Generate onClose={() => setGenerating(false)} onDone={() => { setGenerating(false); reload() }} />}
      {openId !== null && <Detail key={openId} id={openId} admin={admin} onClose={() => setOpenId(null)} onChanged={reload} />}
    </>
  )
}
