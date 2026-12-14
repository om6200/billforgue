import { createContext, useContext, useState, type ReactNode } from 'react'
import api, { tokens } from './api'

type Auth = {
  loggedIn: boolean
  email: string | null
  role: string | null
  login: (email: string, password: string) => Promise<void>
  logout: () => Promise<void>
}

const AuthContext = createContext<Auth>(null!)

function readClaims() {
  const t = tokens.access
  if (!t) return null
  try {
    return JSON.parse(atob(t.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
  } catch {
    return null
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [claims, setClaims] = useState(readClaims())

  async function login(email: string, password: string) {
    const res = await api.post('/auth/login', { email, password })
    tokens.set(res.data.accessToken, res.data.refreshToken)
    setClaims(readClaims())
  }

  async function logout() {
    try { await api.post('/auth/logout', { refreshToken: tokens.refresh }) } catch { /* ignore */ }
    tokens.clear()
    setClaims(null)
  }

  return (
    <AuthContext.Provider
      value={{ loggedIn: !!claims, email: claims?.email ?? null, role: claims?.role ?? null, login, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
