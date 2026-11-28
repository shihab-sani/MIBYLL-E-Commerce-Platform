import { createContext, useContext, useEffect, useState } from 'react'
import api from '../api/axios'
import { session } from '../api/session' // <-- Import session

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
    const [user, setUser] = useState(null)
    const [isAuthenticated, setIsAuthenticated] = useState(false)
    const [loading, setLoading] = useState(true)

    useEffect(() => {
        const initializeAuth = async () => {
            // FIXED: Read from sessionStorage
            const token = session.getToken()
            if (!token) {
                setLoading(false)
                return
            }

            try {
                // FIXED: No need for manual headers, axios.js does this
                const { data } = await api.get('/auth/me')
                setUser(data)
                setIsAuthenticated(true)
                // Update the session with the user data
                session.set(token, data)
            } catch (err) {
                console.error("Auth init failed:", err.response?.data || err.message)
                session.clear()
                setUser(null)
                setIsAuthenticated(false)
            } finally {
                setLoading(false)
            }
        }

        initializeAuth()
    }, [])

    const login = async (email, password) => {
        const { data } = await api.post('/auth/login', { email, password })
        session.set(data.token, data) // <-- Use session
        setUser(data)
        setIsAuthenticated(true)
        return data
    }

    const register = async (formData) => {
        const { data } = await api.post('/auth/register', formData)
        session.set(data.token, data) // <-- Use session
        setUser(data)
        setIsAuthenticated(true)
        return data
    }

    const logout = () => {
        session.clear() // <-- Use session
        setUser(null)
        setIsAuthenticated(false)
    }

    const isAdminPanelUser = user?.role === 'ROLE_ADMIN' || user?.role === 'ROLE_SUBADMIN'

    return (
        <AuthContext.Provider value={{
            user,
            isAuthenticated,
            loading,
            login,
            register,
            logout,
            isAdminPanelUser
        }}>
            {!loading && children}
        </AuthContext.Provider>
    )
}

export const useAuth = () => useContext(AuthContext)
