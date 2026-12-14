import { useState } from 'react'
import { useAuth } from '../auth'
import { api, btn, btn2, errMsg, Field, input, Modal, PageHeader, Status, Table, td, useAction, useList, type Row } from '../ui'

function CustomerForm({ row, onClose, onDone }: { row: Row | null; onClose: () => void; onDone: () => void }) {
  const [f, setF] = useState({ name: row?.name ?? '', email: row?.email ?? '', phone: row?.phone ?? '' })
  const { busy, error, run } = useAction()
  const body = { name: f.name, email: f.email, phone: f.phone || null }
  const save = () => run(() => (row ? api.put(`/customers/${row.id}`, body) : api.post('/customers', body)), onDone)

  return (
    <Modal title={row ? 'Edit customer' : 'New customer'} onClose={onClose}>
      <Field label="Name"><input className={input} value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} /></Field>
      <Field label="Email"><input className={input} type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} /></Field>
      <Field label="Phone (optional)"><input className={input} value={f.phone} onChange={(e) => setF({ ...f, phone: e.target.value })} /></Field>
      {error && <p className="mb-3 text-sm text-red-600">{error}</p>}
      <button className={btn} disabled={busy} onClick={save}>Save customer</button>
    </Modal>
  )
}

export default function Customers() {
  const admin = useAuth().role === 'TENANT_ADMIN'
  const [q, setQ] = useState('')
  const { rows, loading, error, reload } = useList(`/customers?size=100&q=${encodeURIComponent(q)}`)
  const [edit, setEdit] = useState<Row | 'new' | null>(null)

  async function remove(c: Row) {
    if (!confirm(`Delete ${c.name}?`)) return
    try { await api.delete(`/customers/${c.id}`); reload() } catch (e) { alert(errMsg(e)) }
  }

  return (
    <>
      <PageHeader title="Customers">
        <input className={`${input} w-56`} placeholder="Search name or email" value={q} onChange={(e) => setQ(e.target.value)} />
        {admin && <button className={btn} onClick={() => setEdit('new')}>New customer</button>}
      </PageHeader>
      <Status loading={loading} error={error} count={rows.length} />
      <Table head={['Name', 'Email', 'Phone', '']} empty={!loading && rows.length === 0 ? 'No customers yet. Add one to start billing.' : undefined}>
        {rows.map((c) => (
          <tr key={c.id}>
            <td className={td}>{c.name}</td>
            <td className={td}>{c.email}</td>
            <td className={td}>{c.phone ?? '-'}</td>
            <td className={`${td} space-x-2 text-right`}>
              {admin && <button className={btn2} onClick={() => setEdit(c)}>Edit</button>}
              {admin && <button className={btn2} onClick={() => remove(c)}>Delete</button>}
            </td>
          </tr>
        ))}
      </Table>
      {edit && <CustomerForm row={edit === 'new' ? null : edit} onClose={() => setEdit(null)} onDone={() => { setEdit(null); reload() }} />}
    </>
  )
}
