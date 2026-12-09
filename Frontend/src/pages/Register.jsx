import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import toast from 'react-hot-toast'
import { useAuth } from '../context/AuthContext'
import { COUNTRIES, COUNTRY_CITIES } from '../data/locations'
import Turnstile from '../components/Turnstile'
import { BACKEND_URL } from '../api/axios'

export default function Register() {
    const { register } = useAuth()
    const navigate = useNavigate()

    const [form, setForm] = useState({
        fullName: '', email: '', password: '', phone: '',
        address: '', country: 'BD', city: 'Dhaka', zipCode: ''
    })

    const [loading, setLoading] = useState(false)
    const [showPassword, setShowPassword] = useState(false)
    const [turnstileToken, setTurnstileToken] = useState('');

    const submit = async (e) => {
        e.preventDefault()

        if (!turnstileToken) {
            toast.error('Please complete the security check');
            return;
        }

        setLoading(true)
        try {
            // ✅ Pass token
            const data = await register(form, turnstileToken)
            toast.success(`Welcome, ${data.fullName.split(' ')[0]}`)
            navigate('/', { replace: true })
        } catch (err) {
            toast.error(err.response?.data?.message || 'Registration failed')
            if (window.turnstile) window.turnstile.reset();
            setTurnstileToken('');
        } finally {
            setLoading(false)
        }
    }

    const handleGoogleSignup = () => {
        window.location.href = `${BACKEND_URL}/oauth2/authorization/google`;
    };

    const set = (k, v) => setForm(f => ({ ...f, [k]: v }))

    return (
        <div className="min-h-screen flex flex-col items-center justify-start px-5 pt-40 pb-16">
            <div className="w-full max-w-lg">
                <div className="text-center mb-14">
                    <h1 className="text-4xl font-serif mb-4">Create Account</h1>
                    <p className="text-sm text-neutral-500">Join Mibyll for a tailored experience</p>
                </div>

                <form onSubmit={submit} className="space-y-5">
                    <div className="grid md:grid-cols-2 gap-5">
                        <div className="md:col-span-2">
                            <label className="label-field">Full Name *</label>
                            <input required value={form.fullName} onChange={e => set('fullName', e.target.value)} className="input-field" />
                        </div>

                        <div className="md:col-span-2">
                            <label className="label-field">Email *</label>
                            <input type="email" required value={form.email} onChange={e => set('email', e.target.value)} className="input-field" placeholder="you@example.com" />
                        </div>

                        <div className="md:col-span-2">
                            <label className="label-field">Phone (Optional)</label>
                            <input value={form.phone} onChange={e => set('phone', e.target.value)} className="input-field" />
                        </div>

                        <div className="md:col-span-2">
                            <label className="label-field">Address *</label>
                            <textarea required rows="2" value={form.address} onChange={e => set('address', e.target.value)} className="input-field resize-none" />
                        </div>

                        <div>
                            <label className="label-field">Country *</label>
                            <select
                                value={form.country}
                                onChange={e => {
                                    set('country', e.target.value)
                                    set('city', '') // Reset city when country changes
                                }}
                                className="input-field"
                            >
                                {COUNTRIES.map(c => <option key={c.code} value={c.code}>{c.name}</option>)}
                            </select>
                        </div>

                        <div>
                            <label className="label-field">City *</label>
                            {COUNTRY_CITIES[form.country]?.length > 0 ? (
                                <select value={form.city} onChange={e => set('city', e.target.value)} className="input-field">
                                    <option value="">Select City</option>
                                    {COUNTRY_CITIES[form.country].map(city => (
                                        <option key={city} value={city}>{city}</option>
                                    ))}
                                </select>
                            ) : (
                                <input required value={form.city} onChange={e => set('city', e.target.value)} className="input-field" placeholder="Enter city name" />
                            )}
                        </div>

                        <div className="md:col-span-2">
                            <label className="label-field">Zip Code</label>
                            <input value={form.zipCode} onChange={e => set('zipCode', e.target.value)} className="input-field" placeholder="e.g. 1207" />
                        </div>

                        {/* PASSWORD INPUT WITH TOGGLE */}
                        <div className="md:col-span-2">
                            <label className="label-field">Password *</label>
                            <div className="relative">
                                <input
                                    type={showPassword ? 'text' : 'password'}
                                    required
                                    value={form.password}
                                    onChange={e => set('password', e.target.value)}
                                    className="input-field pr-10"
                                    placeholder="••••••••"
                                />
                                <button
                                    type="button"
                                    onClick={() => setShowPassword(!showPassword)}
                                    className="absolute right-3 top-1/2 -translate-y-1/2 text-muted hover:text-fg focus:outline-none"
                                    tabIndex="-1"
                                >
                                    {showPassword ? (
                                        // Eye Off Icon
                                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5">
                                            <path d="M9.88 9.88a3 3 0 1 0 4.24 4.24"/>
                                            <path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c7 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68"/>
                                            <path d="M6.61 6.61A13.526 13.526 0 0 0 2 12s3 7 10 7a9.74 9.74 0 0 0 5.39-1.61"/>
                                            <line x1="2" x2="22" y1="2" y2="22"/>
                                        </svg>
                                    ) : (
                                        // Eye Open Icon
                                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5">
                                            <path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z"/>
                                            <circle cx="12" cy="12" r="3"/>
                                        </svg>
                                    )}
                                </button>
                            </div>
                        </div>
                    </div>

                    <Turnstile onVerify={setTurnstileToken} onExpire={() => setTurnstileToken('')} />

                    <button type="submit" disabled={loading} className="btn-primary w-full mt-4">
                        {loading ? 'Creating Account…' : 'Create Account'}
                    </button>

                    {/* Divider */}
                    <div className="relative flex items-center py-2">
                        <div className="flex-grow border-t border-c"></div>
                        <span className="flex-shrink-0 mx-4 text-xs text-muted uppercase tracking-widest2">Or</span>
                        <div className="flex-grow border-t border-c"></div>
                    </div>

                    {/* Google Signup Button */}
                    <button
                        type="button"
                        onClick={handleGoogleSignup}
                        className="btn-outline w-full flex items-center justify-center gap-3"
                    >
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
                            <path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4"/>
                            <path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/>
                            <path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z" fill="#FBBC05"/>
                            <path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/>
                        </svg>
                        Sign up with Google
                    </button>
                </form>

                <p className="text-center text-sm text-neutral-500 mt-10">
                    Already have an account?{' '}
                    <Link to="/login" className="text-ink underline">Sign In</Link>
                </p>
            </div>
        </div>
    )
}
