import axios from 'axios'
import { session } from './session'

export const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api'
// Backend origin without the /api suffix. Google login must go to the backend directly.
export const BACKEND_URL = API_URL.replace(/\/api\/?$/, '')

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

let isRefreshing = false
let failedQueue = []

const processQueue = (error, token = null) => {
    failedQueue.forEach(prom => {
        if (error) prom.reject(error)
        else prom.resolve(token)
    })
    failedQueue = []
}

api.interceptors.response.use(
    (res) => res,
    async (err) => {
        const originalRequest = err.config

        if (err.response?.status === 401 && !originalRequest._retry && !originalRequest.url.includes('/auth/login')) {
            if (isRefreshing) {
                return new Promise(function(resolve, reject) {
                    failedQueue.push({ resolve, reject })
                }).then(token => {
                    originalRequest.headers.Authorization = `Bearer ${token}`
                    return api(originalRequest)
                }).catch(err => Promise.reject(err))
            }

            originalRequest._retry = true
            isRefreshing = true
            const refreshToken = session.getRefreshToken()

            if (!refreshToken) {
                session.clear()
                window.location.href = '/login'
                return Promise.reject(err)
            }

            try {
                const { data } = await axios.post(`${API_URL}/auth/refresh`, { refreshToken })

                session.setTokenOnly(data.token)
                // We don't necessarily get a new user object, but we update the refresh token
                sessionStorage.setItem('refresh_token', data.refreshToken)

                api.defaults.headers.common['Authorization'] = `Bearer ${data.token}`
                originalRequest.headers.Authorization = `Bearer ${data.token}`

                processQueue(null, data.token)
                return api(originalRequest)
            } catch (refreshError) {
                processQueue(refreshError, null)
                session.clear()
                if (!window.location.pathname.startsWith('/login')) {
                    window.location.href = '/login'
                }
                return Promise.reject(refreshError)
            } finally {
                isRefreshing = false
            }
        }
        return Promise.reject(err)
    }
)

export default api
