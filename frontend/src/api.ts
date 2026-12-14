import axios from 'axios'

const api = axios.create({ baseURL: '/api/v1' })

export const tokens = {
  get access() { return localStorage.getItem('accessToken') },
  get refresh() { return localStorage.getItem('refreshToken') },
  set(a: string, r: string) {
    localStorage.setItem('accessToken', a)
    localStorage.setItem('refreshToken', r)
  },
  clear() {
    localStorage.removeItem('accessToken')
    localStorage.removeItem('refreshToken')
  },
}

api.interceptors.request.use((config) => {
  if (tokens.access) config.headers.Authorization = `Bearer ${tokens.access}`
  return config
})

// One shared refresh call: refresh tokens rotate, so parallel refreshes would look like token reuse.
let refreshing: Promise<string> | null = null

async function refreshAccessToken(): Promise<string> {
  const res = await axios.post('/api/v1/auth/refresh', { refreshToken: tokens.refresh })
  tokens.set(res.data.accessToken, res.data.refreshToken)
  return res.data.accessToken
}

api.interceptors.response.use(
  (res) => res,
  async (error) => {
    const original = error.config
    const url: string = original?.url ?? ''
    const skip = url.includes('/auth/login') || url.includes('/auth/refresh')
    if (error.response?.status === 401 && !original._retry && !skip && tokens.refresh) {
      original._retry = true
      try {
        refreshing ??= refreshAccessToken().finally(() => { refreshing = null })
        const newToken = await refreshing
        original.headers.Authorization = `Bearer ${newToken}`
        return api(original)
      } catch {
        tokens.clear()
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  },
)

export default api
