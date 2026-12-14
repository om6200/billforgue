import { useState } from 'react'
import { useAuth } from '../auth'
import { api, btn, btn2, errMsg, Field, input, Modal, money, PageHeader, Status, Table, td, useAction, useList, type Row } from '../ui'

function PlanForm({ row, onClose, onDone }: { row: Row | null; onClose: () => void; onDone: () => void }) {
  const [f, setF] = useState({
    name: row?.name ?? '', code: row?.code ?? '', billingInterval: row?.billingInterval ?? 'MONTHLY',
    basePrice: row?.basePrice ?? '', currency: row?.currency ?? 'INR', includedUnits: row?.includedUnits ?? 0,
    overagePricePerUnit: row?.overagePricePerUnit ?? 0, trialDays: row?.trialDays ?? 0, active: row?.active ?? true,
  })
  const { busy, error, run } = useAction()
  const set = (k: string, v: unknown) => setF({ ...f, [k]: v })
  const body = {
    ...f, basePrice: Number(f.basePrice), includedUnits: Number(f.includedUnits),
    overagePricePerUnit: Number(f.overagePricePerUnit), trialDays: Number(f.trialDays),
  }
  const save = () => run(() => (row ? api.put(`/plans/${row.id}`, body) : api.post('/plans', body)), onDone)

  return (
    <Modal title={row ? 'Edit plan' : 'New plan'} onClose={onClose}>
      <Field label="Name"><input className={input} value={f.name} onChange={(e) => set('name', e.target.value)} /></Field>
      <Field label="Code"><input className={input} value={f.code} onChange={(e) => set('code', e.target.value)} /></Field>
      <Field label="Billing interval">
        <select className={input} value={f.billingInterval} onChange={(e) => set('billingInterval', e.target.value)}>
          <option>MONTHLY</option><option>YEARLY</option>
        </select>
      </Field>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Base price"><input className={input} type="number" step="0.01" value={f.basePrice} onChange={(e) => set('basePrice', e.target.value)} /></Field>
        <Field label="Currency"><input className={input} maxLength={3} value={f.currency} onChange={(e) => set('currency', e.target.value.toUpperCase())} /></Field>
        <Field label="Included units"><input className={input} type="number" value={f.includedUnits} onChange={(e) => set('includedUnits', e.target.value)} /></Field>
        <Field label="Price per extra unit"><input className={input} type="number" step="0.0001" value={f.overagePricePerUnit} onChange={(e) => set('overagePricePerUnit', e.target.value)} /></Field>
        <Field label="Trial days"><input className={input} type="number" value={f.trialDays} onChange={(e) => set('trialDays', e.target.value)} /></Field>
      </div>
      <label className="mb-3 flex items-center gap-2 text-sm">
        <input type="checkbox" checked={f.active} onChange={(e) => set('active', e.target.checked)} /> Active (can be used for new subscriptions)
      </label>
      {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
      <button className={btn} disabled={busy} onClick={save}>Save plan</button>
    </Modal>
  )
}

export default function Plans() {
  const admin = useAuth().role === 'TENANT_ADMIN'
  const { rows, loading, error, reload } = useList('/plans?size=100')
  const [edit, setEdit] = useState<Row | 'new' | null>(null)

  async function remove(p: Row) {
    if (!confirm(`Delete plan ${p.name}? Existing subscriptions keep working.`)) return
    try { await api.delete(`/plans/${p.id}`); reload() } catch (e) { alert(errMsg(e)) }
  }

  return (
    <>
      <PageHeader title="Plans">
        {admin && <button className={btn} onClick={() => setEdit('new')}>New plan</button>}
      </PageHeader>
      <Status loading={loading} error={error} count={rows.length} />
      <Table head={['Name', 'Code', 'Price', 'Interval', 'Included', 'Extra unit', 'Trial', 'Active', '']}
             empty={!loading && rows.length === 0 ? 'No plans yet. Create a plan before adding subscriptions.' : undefined}>
        {rows.map((p) => (
          <tr key={p.id}>
            <td className={td}>{p.name}</td>
            <td className={td}>{p.code}</td>
            <td className={td}>{money(p.basePrice, p.currency)}</td>
            <td className={td}>{p.billingInterval}</td>
            <td className={td}>{p.includedUnits}</td>
            <td className={td}>{p.overagePricePerUnit}</td>
            <td className={td}>{p.trialDays} days</td>
            <td className={td}>{p.active ? 'Yes' : 'No'}</td>
            <td className={`${td} space-x-2 whitespace-nowrap text-right`}>
              {admin && <button className={btn2} onClick={() => setEdit(p)}>Edit</button>}
              {admin && <button className={btn2} onClick={() => remove(p)}>Delete</button>}
            </td>
          </tr>
        ))}
      </Table>
      {edit && <PlanForm row={edit === 'new' ? null : edit} onClose={() => setEdit(null)} onDone={() => { setEdit(null); reload() }} />}
    </>
  )
}
