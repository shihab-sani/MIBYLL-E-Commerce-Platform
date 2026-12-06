import { NavLink, Outlet, Link, useLocation } from 'react-router-dom'
import { useEffect, useState } from 'react'
import { useAuth } from '../../context/AuthContext'
import ThemeToggle from '../../components/ThemeToggle'
import api from '../../api/axios'

const nav = [
    { to: '/admin', label: 'Dashboard', end: true },
    { to: '/admin/banners', label: 'Banners' },
    { to: '/admin/products', label: 'Products' },
    { to: '/admin/featured-products', label: 'Featured Products' },
    { to: '/admin/coffer', label: 'Coffer' },
    { to: '/admin/categories', label: 'Categories' },
    { to: '/admin/orders', label: 'Orders' },
    { to: '/admin/customers', label: 'Customers' },
    { to: '/admin/delivery', label: 'Delivery Charges' },
    { to: '/admin/requests', label: 'Requests' },
    { to: '/admin/footer', label: 'Footer' },
    { to: '/admin/profile', label: 'My Account' },
    { to: '/admin/sub-admins', label: 'Sub-Admins', adminOnly: true },
    { to: '/admin/audit', label: 'Audit Log', adminOnly: true },
]

export default function AdminLayout() {
    const { user, isAdmin } = useAuth()
    const visibleNav = nav.filter(item => !item.adminOnly || isAdmin)
    const location = useLocation()

    // ✅ NEW: State for mobile menu
    const [isMobileMenuOpen, setIsMobileMenuOpen] = useState(false)

    const [unreadRequestsCount, setUnreadRequestsCount] = useState(0)
    const [pendingOrdersCount, setPendingOrdersCount] = useState(0)
    const [refundRequestsCount, setRefundRequestsCount] = useState(0)
    const [unseenReviewsCount, setUnseenReviewsCount] = useState(0)

    const fetchUnreadCount = () => {
        api.get('/admin/requests')
            .then(r => {
                const unreadCount = r.data.filter(req => req.hasUnreadAdmin === true).length
                setUnreadRequestsCount(unreadCount)
            })
            .catch(() => setUnreadRequestsCount(0))
    }

    const fetchUnseenReviewsCount = () => {
        api.get('/admin/reviews/count-unseen')
            .then(r => setUnseenReviewsCount(r.data))
            .catch(() => setUnseenReviewsCount(0))
    }

    const fetchRefundRequestsCount = () => {
        api.get('/admin/orders/count-refunds')
            .then(r => setRefundRequestsCount(r.data))
            .catch(() => setRefundRequestsCount(0))
    }

    const fetchPendingOrdersCount = () => {
        api.get('/admin/orders/count-pending')
            .then(r => setPendingOrdersCount(r.data))
            .catch(() => setPendingOrdersCount(0))
    }

    useEffect(() => {
        fetchUnreadCount()
        fetchPendingOrdersCount()
        fetchRefundRequestsCount()
        fetchUnseenReviewsCount()

        window.addEventListener('refreshAdminBadge', fetchUnreadCount)
        window.addEventListener('refreshAdminOrderBadge', () => {
            fetchPendingOrdersCount()
            fetchRefundRequestsCount()
        })
        window.addEventListener('refreshAdminReviewBadge', fetchUnseenReviewsCount)

        return () => {
            window.removeEventListener('refreshAdminBadge', fetchUnreadCount)
            window.removeEventListener('refreshAdminOrderBadge', () => {
                fetchPendingOrdersCount()
                fetchRefundRequestsCount()
            })
            window.removeEventListener('refreshAdminReviewBadge', fetchUnseenReviewsCount)
        }
    }, [])

    // ✅ NEW: Close mobile menu on route change
    useEffect(() => {
        setIsMobileMenuOpen(false)
    }, [location.pathname])

    // Extracted nav rendering so we can reuse it for both Desktop and Mobile
    const renderNavLinks = () => (
        visibleNav.map(item => (
            <NavLink key={item.to} to={item.to} end={item.end}
                     className={({ isActive }) =>
                         `flex items-center px-4 py-3 text-[11px] uppercase tracking-widest2 transition-colors
                      ${isActive ? 'bg-white/10 text-white' : 'text-neutral-400 hover:text-white hover:bg-white/5'}`}>
                <span>{item.label}</span>

                {item.to === '/admin/requests' && unreadRequestsCount > 0 && (
                    <span className="bg-red-500 text-white text-[10px] rounded-full px-2 py-0.5 ml-auto">
                        {unreadRequestsCount}
                    </span>
                )}

                {item.to === '/admin/orders' && (pendingOrdersCount + refundRequestsCount) > 0 && (
                    <span className="bg-red-500 text-white text-[10px] rounded-full px-2 py-0.5 ml-auto">
                        {pendingOrdersCount + refundRequestsCount}
                    </span>
                )}

                {item.to === '/admin/customers' && unseenReviewsCount > 0 && (
                    <span className="bg-red-500 text-white text-[10px] rounded-full px-2 py-0.5 ml-auto">
                        {unseenReviewsCount}
                    </span>
                )}
            </NavLink>
        ))
    )

    return (
        <div className="flex h-screen bg-surface overflow-hidden" style={{ background: 'rgb(var(--paper))' }}>

            {/* ✅ DESKTOP SIDEBAR (Hidden on Mobile) */}
            <aside className="w-60 bg-ink text-white hidden lg:flex flex-col fixed h-screen z-20">
                <div className="p-7 border-b border-white/10 shrink-0">
                    <Link to="/" className="text-lg font-serif tracking-[0.3em] uppercase">Mibyll</Link>
                    <p className="text-[9px] uppercase tracking-widest2 text-neutral-500 mt-2">Admin Console</p>
                </div>
                <nav className="flex-1 p-5 space-y-1 overflow-y-auto custom-scrollbar">
                    {renderNavLinks()}
                </nav>
                <div className="p-5 border-t border-white/10 shrink-0">
                    <div className="flex items-center justify-between mb-3">
                        <p className="text-[10px] text-neutral-500 uppercase tracking-widest2">Signed in</p>
                        <ThemeToggle className="text-neutral-400 hover:text-white" />
                    </div>
                    <p className="text-xs truncate text-white">{user?.email}</p>
                    <Link to="/" className="block mt-4 text-[10px] uppercase tracking-widest2 text-neutral-400 hover:text-white">
                        ← Back to Store
                    </Link>
                </div>
            </aside>

            {/* ✅ MOBILE DRAWER (Hidden on Desktop) */}
            {isMobileMenuOpen && (
                <div className="fixed inset-0 z-50 flex lg:hidden">
                    {/* Overlay */}
                    <div
                        className="fixed inset-0 bg-black/60 backdrop-blur-sm"
                        onClick={() => setIsMobileMenuOpen(false)}
                    />

                    {/* Drawer Content */}
                    <aside className="relative w-64 bg-ink text-white flex flex-col h-full animate-slide-in shadow-2xl">
                        <div className="p-5 border-b border-white/10 flex justify-between items-center shrink-0">
                            <Link to="/" className="text-lg font-serif tracking-[0.3em] uppercase">Mibyll</Link>
                            <button onClick={() => setIsMobileMenuOpen(false)} className="text-neutral-400 hover:text-white">
                                <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5">
                                    <path d="M18 6L6 18M6 6l12 12" />
                                </svg>
                            </button>
                        </div>

                        <nav className="flex-1 p-4 space-y-1 overflow-y-auto custom-scrollbar">
                            {renderNavLinks()}
                        </nav>

                        <div className="p-5 border-t border-white/10 shrink-0">
                            <div className="flex items-center justify-between mb-3">
                                <p className="text-[10px] text-neutral-500 uppercase tracking-widest2">Signed in</p>
                                <ThemeToggle className="text-neutral-400 hover:text-white" />
                            </div>
                            <p className="text-xs truncate text-white">{user?.email}</p>
                            <Link to="/" className="block mt-4 text-[10px] uppercase tracking-widest2 text-neutral-400 hover:text-white">
                                ← Back to Store
                            </Link>
                        </div>
                    </aside>
                </div>
            )}

            {/* MAIN CONTENT AREA */}
            <div id="admin-scroll-container" className="flex-1 lg:ml-60 h-full overflow-y-auto flex flex-col">

                {/* ✅ MOBILE HEADER (Added Hamburger Button) */}
                <div className="lg:hidden bg-ink text-white px-4 py-3 flex items-center justify-between shrink-0 sticky top-0 z-40 shadow-md">
                    <div className="flex items-center gap-3">
                        <button
                            onClick={() => setIsMobileMenuOpen(true)}
                            className="p-1 -ml-1 text-neutral-400 hover:text-white focus:outline-none"
                        >
                            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5">
                                <path d="M4 6h16M4 12h16M4 18h16" />
                            </svg>
                        </button>
                        <span className="font-serif tracking-[0.2em] uppercase text-sm">Mibyll Admin</span>
                    </div>

                    <div className="flex items-center gap-4">
                        <ThemeToggle />
                        <Link to="/" className="text-[10px] uppercase tracking-widest2 text-neutral-400 hover:text-white">Store</Link>
                    </div>
                </div>

                <main className="p-5 lg:p-10 flex-1">
                    <div key={location.pathname} className="animate-page-in">
                        <Outlet />
                    </div>
                </main>
            </div>
        </div>
    )
}
