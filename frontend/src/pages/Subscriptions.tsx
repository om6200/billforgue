import { useState } from 'react'
import { useAuth } from '../auth'
import { api, Badge, btn, btn2, day, Field, input, Modal, PageHeader, Status, Table, td, useAction, useList, type Row } from '../ui'

function NewSubscription({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const customers = useList('/customers?size=100').rows
  const plans = useList('/plans?size=100&active=true').rows
  const [customerId, setCustomerId] = useState('')
  const [planId, setPlanId] = useState('')
  const { busy, error, run } = useAction()
  const save = () => run(() => api.post('/subscriptions', { customerId: Number(customerId), planId: Number(planId) }), onDone)

  return (
    <Modal title="New subscription" onClose={onClose}>
      <Field label="Customer">
        <select className={input} value={customerId} onChange={(e) => setCustomerId(e.target.value)}>
          <option value="">Choose a customer</option>
          {customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select>
      </Field>
      <Field label="Plan">
        <select className={input} value={planId} onChange={(e) => setPlanId(e.target.value)}>
          <option value="">Choose a plan</option>
          {plans.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.basePrice} {p.currency})</option>)}
        </select>
      </Field>
      {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
      <button className={btn} disabled={busy || !customerId || !planId} onClick={save}>Start subscription</button>
    </Modal>
  )
}

function ChangePlan({ sub, onClose, onDone }: { sub: Row; onClose: () => void; onDone: () => void }) {
  const plans = useList('/plans?size=100&active=true').rows.filter((p) => p.id !== sub.planId)
  const [newPlanId, setNewPlanId] = useState('')
  const { busy, error, run } = useAction()
  const save = () => run(() => api.post(`/subscriptions/${sub.id}/change-plan`, { newPlanId: Number(newPlanId) }), onDone)

  return (
    <Modal title="Change plan" onClose={onClose}>
      <p className="mb-3 text-sm text-slate-600">The new plan starts at the next billing period.</p>
      <Field label="New plan">
        <select className={input} value={newPlanId} onChange={(e) => setNewPlanId(e.target.value)}>
          <option value="">Choose a plan</option>
          {plans.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.basePrice} {p.currency})</option>)}
        </select>
      </Field>
      {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
      <button className={btn} disabled={busy || !newPlanId} onClick={save}>Change plan</button>
    </Modal>
  )
}

function CancelSub({ sub, onClose, onDone }: { sub: Row; onClose: () => void; onDone: () => void }) {
  const { busy, error, run } = useAction()
  const cancel = (atPeriodEnd: boolean) => run(() => api.post(`/subscriptions/${sub.id}/cancel`, { atPeriodEnd }), onDone)

  return (
    <Modal title="Cancel subscription" onClose={onClose}>
      <p className="mb-4 text-sm text-slate-600">Cancel {sub.customerName}'s {sub.planName} subscription?</p>
      {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
      <div className="flex gap-2">
        <button className={btn} disabled={busy} onClick={() => cancel(true)}>Cancel at period end</button>
        <button className={btn2} disabled={busy} onClick={() => cancel(false)}>Cancel now</button>
      </div>
    </Modal>
  )
}

function AddUsage({ sub, onClose }: { sub: Row; onClose: () => void }) {
  const [metric, setMetric] = useState('api_calls')
  const [quantity, setQuantity] = useState('100')
  const [done, setDone] = useState(false)
  const { busy, error, run } = useAction()
  const send = () => run(
    () => api.post('/usage', { subscriptionId: sub.id, metric, quantity: Number(quantity) },
      { headers: { 'Idempotency-Key': crypto.randomUUID() } }),
    () => setDone(true))

  return (
    <Modal title="Add test usage" onClose={onClose}>
      <Field label="Metric"><input className={input} value={metric} onChange={(e) => setMetric(e.target.value)} /></Field>
      <Field label="Quantity"><input className={input} type="number" value={quantity} onChange={(e) => setQuantity(e.target.value)} /></Field>
      {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
      {done && <p className="mb-3 text-sm text-green-700">Usage recorded.</p>}
      <button className={btn} disabled={busy} onClick={send}>Record usage</button>
    </Modal>
  )
}

export default function Subscriptions() {
  const admin = useAuth().role === 'TENANT_ADMIN'
  const [status, setStatus] = useState('')
  const { rows, loading, error, reload } = useList(`/subscriptions?size=100${status ? `&status=${status}` : ''}`)
  const [creating, setCreating] = useState(false)
  const [act, setAct] = useState<{ kind: 'plan' | 'cancel' | 'usage'; sub: Row } | null>(null)
  const closeAct = () => setAct(null)
  const doneAct = () => { setAct(null); reload() }

  return (
    <>
      <PageHeader title="Subscriptions">
        <select className={`${input} w-40`} value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">All statuses</option>
          {['TRIAL', 'ACTIVE', 'PAST_DUE', 'CANCELLED'].map((s) => <option key={s}>{s}</option>)}
        </select>
        {admin && <button className={btn} onClick={() => setCreating(true)}>New subscription</button>}
      </PageHeader>
      <Status loading={loading} error={error} count={rows.length} />
      <Table head={['Customer', 'Plan', 'Status', 'Period ends', 'Next plan', '']}
             empty={!loading && rows.length === 0 ? 'No subscriptions yet. Start one for a customer.' : undefined}>
        {rows.map((s) => (
          <tr key={s.id}>
            <td className={td}>{s.customerName}</td>
            <td className={td}>{s.planName}</td>
            <td className={td}>
              <Badge s={s.status} />
              {s.cancelAtPeriodEnd && <span className="ml-2 text-xs text-slate-500">cancels at period end</span>}
            </td>
            <td className={td}>{day(s.currentPeriodEnd)}</td>
            <td className={td}>{s.nextPlanName ?? '-'}</td>
            <td className={`${td} space-x-2 whitespace-nowrap text-right`}>
              <button className={btn2} disabled={s.status === 'CANCELLED'} onClick={() => setAct({ kind: 'usage', sub: s })}>Add usage</button>
              {admin && <button className={btn2} disabled={s.status === 'CANCELLED'} onClick={() => setAct({ kind: 'plan', sub: s })}>Change plan</button>}
              {admin && <button className={btn2} disabled={s.status === 'CANCELLED'} onClick={() => setAct({ kind: 'cancel', sub: s })}>Cancel</button>}
            </td>
          </tr>
        ))}
      </Table>
      {creating && <NewSubscription onClose={() => setCreating(false)} onDone={() => { setCreating(false); reload() }} />}
      {act?.kind === 'plan' && <ChangePlan sub={act.sub} onClose={closeAct} onDone={doneAct} />}
      {act?.kind === 'cancel' && <CancelSub sub={act.sub} onClose={closeAct} onDone={doneAct} />}
      {act?.kind === 'usage' && <AddUsage sub={act.sub} onClose={closeAct} />}
    </>
  )
}
