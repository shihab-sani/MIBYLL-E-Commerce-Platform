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
        const isAuthEndpoint = originalRequest.url.includes('/auth/login') || originalRequest.url.includes('/auth/refresh')

        if (err.response?.status === 401 && !originalRequest._retry && !isAuthEndpoint) {
            if (isRefreshing) {
                // If refreshing, queue this request until refresh finishes
                return new Promise(function(resolve, reject) {
                    failedQueue.push({ resolve, reject })
                }).then(token => {
                    originalRequest.headers['Authorization'] = 'Bearer ' + token
                    return api(originalRequest)
                }).catch(err => {
                    return Promise.reject(err)
                })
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

                session.set(data.accessToken, data.refreshToken, data)

                api.defaults.headers.common['Authorization'] = 'Bearer ' + data.accessToken
                originalRequest.headers['Authorization'] = 'Bearer ' + data.accessToken

                processQueue(null, data.accessToken)
                return api(originalRequest)
            } catch (refreshError) {
                processQueue(refreshError, null)
                session.clear()
                window.location.href = '/login'
                return Promise.reject(refreshError)
            } finally {
                isRefreshing = false
            }
        }

        if (err.response?.status === 403) {
            // Handle Forbidden
        }

        return Promise.reject(err)
    }
)

export default api
