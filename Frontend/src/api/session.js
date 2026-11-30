const TOKEN_KEY = 'token'
const REFRESH_TOKEN_KEY = 'refresh_token'
const USER_KEY = 'user'

export const session = {
    getToken: () => sessionStorage.getItem(TOKEN_KEY),
    getRefreshToken: () => sessionStorage.getItem(REFRESH_TOKEN_KEY),
    getUser: () => {
        const raw = sessionStorage.getItem(USER_KEY)
        return raw ? JSON.parse(raw) : null
    },
    set: (token, refreshToken, user) => {
        sessionStorage.setItem(TOKEN_KEY, token)
        if (refreshToken) sessionStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
        sessionStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    setTokenOnly: (token) => {
        sessionStorage.setItem(TOKEN_KEY, token)
    },
    clear: () => {
        sessionStorage.removeItem(TOKEN_KEY)
        sessionStorage.removeItem(REFRESH_TOKEN_KEY)
        sessionStorage.removeItem(USER_KEY)
    },
}
