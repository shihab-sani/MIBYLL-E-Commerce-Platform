const TOKEN_KEY = 'accessToken'
const REFRESH_KEY = 'refreshToken'
const USER_KEY = 'user'

export const session = {
    getToken:        () => sessionStorage.getItem(TOKEN_KEY),
    getRefreshToken: () => sessionStorage.getItem(REFRESH_KEY),
    getUser:         () => {
        const raw = sessionStorage.getItem(USER_KEY)
        return raw ? JSON.parse(raw) : null
    },
    set: (accessToken, refreshToken, user) => {
        sessionStorage.setItem(TOKEN_KEY, accessToken)
        sessionStorage.setItem(REFRESH_KEY, refreshToken)
        sessionStorage.setItem(USER_KEY, JSON.stringify(user))
    },
    clear: () => {
        sessionStorage.removeItem(TOKEN_KEY)
        sessionStorage.removeItem(REFRESH_KEY)
        sessionStorage.removeItem(USER_KEY)
    },
}
