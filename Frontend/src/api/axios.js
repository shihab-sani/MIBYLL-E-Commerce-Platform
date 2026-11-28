import axios from 'axios'
import { session } from './session'

export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api'

const api = axios.create({
    baseURL: API_URL,
    headers: { 'Content-Type': 'application/json' },
})

api.interceptors.request.use((config) => {
    const token = session.getToken()
    if (token) config.headers.Authorization = `Bearer ${token}`

    if (config.data instanceof FormData) {
        delete config.headers['Content-Type']
    }
    return config
})

api.interceptors.response.use(
    (res) => res,
    (err) => {
        if (err.response?.status === 401 || err.response?.status === 403) {
            const isAuthEndpoint = err.config?.url?.includes('/auth/login')
            if (!isAuthEndpoint) {
                session.clear()
                // Removed localStorage.clear() to keep it consistent

                if (!window.location.pathname.startsWith('/login')) {
                    const currentPath = window.location.pathname + window.location.search
                    window.location.href = `/login?from=${encodeURIComponent(currentPath)}`
                }
            }
        }
        return Promise.reject(err)
    }
)

export default api
