import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { useCart } from '../context/CartContext'
import { useLocalization } from '../context/LocalizationContext'
import { useWishlist } from '../context/WishlistContext'
import ThemeToggle from './ThemeToggle'
import api from '../api/axios'

export default function Navbar() {
    const { user, logout, isAdminPanelUser, isAuthenticated } = useAuth()
    const { cart } = useCart()
    const { country, countries, setCountry, openModal, language } = useLocalization()
    const { wishlistIds } = useWishlist()
    const navigate = useNavigate()
    const location = useLocation()

    const [categories, setCategories] = useState([])
    const [drawerOpen, setDrawerOpen] = useState(false)
    const [activeCategory, setActiveCategory] = useState(null)
    const [searchOpen, setSearchOpen] = useState(false)
    const [searchValue, setSearchValue] = useState('')
    const [hoveredCategory, setHoveredCategory] = useState(null)
    const [hoverTop, setHoverTop] = useState(0)
    const [unreadReviews, setUnreadReviews] = useState(0)

    const [isScrolled, setIsScrolled] = useState(false)
    const [isHovered, setIsHovered] = useState(false)

    const searchRef = useRef(null)
    const hoverTimeout = useRef(null)

    useEffect(() => {
        if (!isAuthenticated) {
            setUnreadReviews(0)
            return
        }
        const fetchUnread = () => {
            api.get('/orders/reviews/unread-count')
                .then(r => setUnreadReviews(r.data))
                .catch(() => {})
        }
        fetchUnread()
        window.addEventListener('refreshCustomerBadge', fetchUnread)
        return () => window.removeEventListener('refreshCustomerBadge', fetchUnread)
    }, [isAuthenticated])

    useEffect(() => {
        api.get('/categories').then(r => setCategories(r.data)).catch(() => {})
    }, [location.pathname])

    useEffect(() => {
        setSearchOpen(false)
        setDrawerOpen(false)
    }, [location.pathname, location.search])

    useEffect(() => {
        if (!drawerOpen) {
            const timer = setTimeout(() => {
                setActiveCategory(null);
                setHoveredCategory(null);
            }, 500)
            return () => clearTimeout(timer)
        }
    }, [drawerOpen])

    useEffect(() => {
        const onDoc = (e) => {
            if (searchRef.current && !searchRef.current.contains(e.target)) setSearchOpen(false)
        }
        document.addEventListener('mousedown', onDoc)
        return () => document.removeEventListener('mousedown', onDoc)
    }, [])

    useEffect(() => {
        const handleScroll = () => setIsScrolled(window.scrollY > 50)
        window.addEventListener('scroll', handleScroll)
        return () => window.removeEventListener('scroll', handleScroll)
    }, [])

    useEffect(() => {
        if (drawerOpen) document.body.style.overflow = 'hidden'
        else document.body.style.overflow = 'unset'
        return () => { document.body.style.overflow = 'unset' }
    }, [drawerOpen])

    const handleLogout = () => { logout(); navigate('/'); setDrawerOpen(false) }

    const submitSearch = (e) => {
        e.preventDefault()
        const q = searchValue.trim()
        if (!q) return
        setSearchOpen(false)
        setSearchValue('')
        navigate(`/shop?q=${encodeURIComponent(q)}`)
    }

    const handleMouseEnter = (category, e) => {
        if (hoverTimeout.current) clearTimeout(hoverTimeout.current)
        setHoveredCategory(category)
        const rect = e.currentTarget.getBoundingClientRect()
        const safeTop = Math.min(rect.top - 20, window.innerHeight - 350)
        setHoverTop(safeTop)
    }

    const handleMouseLeave = () => {
        hoverTimeout.current = setTimeout(() => {
            setHoveredCategory(null)
        }, 150)
    }

    const isSolid = isScrolled || isHovered

    return (
        <>
            {/* HEADER */}
            <header
                onMouseEnter={() => setIsHovered(true)}
                onMouseLeave={() => setIsHovered(false)}
                className={`fixed top-0 left-0 w-full z-[120] transition-colors duration-300 transform-gpu will-change-transform ${
                    drawerOpen
                        ? 'bg-transparent pointer-events-none'
                        : isSolid
                            ? 'bg-[#050510] text-white shadow-xl pointer-events-auto'
                            : 'bg-transparent text-white pointer-events-auto'
                }`}
            >
                <div className="max-w-[1500px] mx-auto px-4 sm:px-5 lg:px-10">
                    {/* ✅ FIX: Replaced grid-cols-3 with flex to prevent overlapping */}
                    <div className="relative flex items-center justify-between h-20 lg:h-24">

                        {/* LEFT: Hamburger */}
                        <div className="flex justify-start w-1/3 z-[130]">
                            <button
                                onClick={() => setDrawerOpen(!drawerOpen)}
                                aria-label="Menu"
                                className="hover:opacity-60 transition-opacity p-2 -ml-2 focus:outline-none relative"
                            >
                                <div className="w-6 h-5 relative flex flex-col justify-between">
                                    <span className={`block h-[1.5px] w-full bg-current transition-all duration-300 origin-center ${drawerOpen ? 'absolute top-1/2 -translate-y-1/2 rotate-45' : 'absolute top-0'}`} />
                                    <span className={`block h-[1.5px] w-full bg-current transition-all duration-300 ${drawerOpen ? 'opacity-0 absolute top-1/2 -translate-y-1/2' : 'absolute top-1/2 -translate-y-1/2'}`} />
                                    <span className={`block h-[1.5px] w-full bg-current transition-all duration-300 origin-center ${drawerOpen ? 'absolute top-1/2 -translate-y-1/2 -rotate-45' : 'absolute bottom-0'}`} />
                                </div>
                                {unreadReviews > 0 && !drawerOpen && (
                                    <span className="absolute top-0 right-0 bg-red-600 border-2 border-[#050510] w-3.5 h-3.5 rounded-full animate-pulse"></span>
                                )}
                            </button>
                        </div>

                        {/* CENTER: Logo (Absolute positioning ensures it stays perfectly centered) */}
                        <div className="absolute left-1/2 -translate-x-1/2 flex justify-center pointer-events-none">
                            {!drawerOpen && (
                                <Link
                                    to="/"
                                    // ✅ FIX: Reduced tracking and font size on mobile
                                    className="pointer-events-auto text-xl sm:text-2xl lg:text-3xl font-serif tracking-[0.2em] sm:tracking-[0.35em] uppercase whitespace-nowrap"
                                >
                                    Mibyll
                                </Link>
                            )}
                        </div>

                        {/* RIGHT: Icons */}
                        <div className="flex justify-end items-center gap-3 sm:gap-5 lg:gap-6 w-1/3 z-[130]">
                            {!drawerOpen && (
                                <>
                                    <div className="relative flex items-center" ref={searchRef}>
                                        <button onClick={() => setSearchOpen(v => !v)} aria-label="Search" className="hover:opacity-60 transition-opacity flex items-center justify-center">
                                            {/* ✅ FIX: Slightly smaller icons on mobile */}
                                            <svg className="w-5 h-5 lg:w-[22px] lg:h-[22px]" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.2">
                                                <circle cx="11" cy="11" r="7" />
                                                <path d="m20 20-3.5-3.5" />
                                            </svg>
                                        </button>
                                        {searchOpen && (
                                            <form onSubmit={submitSearch} className="absolute top-full right-0 mt-4 w-[calc(100vw-32px)] sm:w-[360px] border border-white/20 bg-black/95 text-white shadow-2xl backdrop-blur-md animate-fade-in">
                                                <input
                                                    autoFocus
                                                    value={searchValue}
                                                    onChange={e => setSearchValue(e.target.value)}
                                                    placeholder="Search products…"
                                                    className="w-full px-5 py-4 text-sm bg-transparent focus:outline-none placeholder:text-gray-400"
                                                />
                                            </form>
                                        )}
                                    </div>

                                    <Link to="/wishlist" className="relative hover:opacity-60 transition-opacity flex items-center justify-center">
                                        <svg className="w-5 h-5 lg:w-[22px] lg:h-[22px]" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.2">
                                            <path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" />
                                        </svg>
                                        {wishlistIds?.length > 0 && (
                                            <span className="absolute -top-1.5 -right-1.5 lg:-top-2 lg:-right-2 bg-white text-red-600 text-[9px] font-bold w-4 h-4 rounded-full flex items-center justify-center shadow-sm">
                                                {wishlistIds.length}
                                            </span>
                                        )}
                                    </Link>

                                    <Link to={isAuthenticated ? "/orders" : "/cart"} className="relative hover:opacity-60 transition-opacity flex items-center justify-center">
                                        <svg className="w-5 h-5 lg:w-[22px] lg:h-[22px]" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.2">
                                            <path d="M6 2 3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z" />
                                            <path d="M3 6h18M16 10a4 4 0 0 1-8 0" />
                                        </svg>
                                        {cart?.totalItems > 0 && (
                                            <span className="absolute -top-1.5 -right-1.5 lg:-top-2 lg:-right-2 bg-white text-red-600 text-[9px] font-bold w-4 h-4 rounded-full flex items-center justify-center shadow-sm">
                                                {cart.totalItems}
                                            </span>
                                        )}
                                    </Link>
                                </>
                            )}
                        </div>
                    </div>
                </div>
            </header>

            {/* MULTI-TIER SLIDING DRAWER */}
            <div className={`fixed inset-0 z-[100] transition-opacity duration-300 ${drawerOpen ? 'opacity-100 pointer-events-auto' : 'opacity-0 pointer-events-none'}`}>
                <div className="absolute inset-0 bg-black/60 backdrop-blur-sm" onClick={() => setDrawerOpen(false)} />

                {/* ✅ FIX: Changed 320px to 85vw on mobile to avoid overflow on very small screens */}
                <div className={`absolute left-0 top-0 h-full w-[85vw] sm:w-[380px] bg-surface shadow-2xl overflow-hidden
                                transition-transform duration-500 ease-[cubic-bezier(0.25,1,0.5,1)] ${drawerOpen ? 'translate-x-0' : '-translate-x-full'}`}>

                    <div className={`relative w-full h-full transition-transform duration-500 ease-[cubic-bezier(0.25,1,0.5,1)]
                                    ${activeCategory ? '-translate-x-full' : 'translate-x-0'}`}>

                        {/* --- PANEL 1: MAIN MENU --- */}
                        <div className="absolute top-0 left-0 w-full h-full flex flex-col bg-surface text-fg">

                            <div className="relative flex items-center justify-center h-20 lg:h-24 border-b border-c shrink-0 pl-16">
                                <span className="text-2xl font-serif tracking-[0.3em] uppercase text-fg">Mibyll</span>
                            </div>

                            <div className="flex-1 overflow-y-auto py-6 custom-scrollbar">
                                <nav className="flex flex-col">

                                    <Link
                                        to="/coffer"
                                        onClick={() => setDrawerOpen(false)}
                                        className="px-8 py-5 text-left text-sm uppercase tracking-widest2 border-b border-c flex justify-between items-center transition-all hover:bg-cbord/10 text-fg/80 hover:text-fg"
                                    >
                                        +880-431-
                                    </Link>

                                    {categories.map(c => {
                                        const hasSubcategories = c.subcategories && c.subcategories.length > 0;
                                        return (
                                            <button
                                                key={c.id}
                                                onMouseEnter={(e) => handleMouseEnter(c, e)}
                                                onMouseLeave={handleMouseLeave}
                                                onClick={() => {
                                                    if (hasSubcategories) {
                                                        setActiveCategory(c);
                                                    } else {
                                                        setDrawerOpen(false);
                                                        navigate(`/shop?category=${c.slug}`);
                                                    }
                                                }}
                                                className="px-8 py-5 text-left text-sm uppercase tracking-widest2 border-b border-c flex justify-between items-center transition-all hover:bg-cbord/10 text-fg/80 hover:text-fg"
                                            >
                                                {c.name}
                                                {hasSubcategories && (
                                                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                                                        <path d="M9 18l6-6-6-6" />
                                                    </svg>
                                                )}
                                            </button>
                                        );
                                    })}
                                </nav>

                                <div className="mt-12 px-8 pb-12 flex flex-col gap-6">
                                    <h3 className="text-[10px] text-muted uppercase tracking-widest border-b border-c pb-2">Account</h3>
                                    {isAuthenticated ? (
                                        <>
                                            {isAdminPanelUser && <Link to="/admin" onClick={() => setDrawerOpen(false)} className="hover:opacity-60 text-fg text-sm">Admin Panel</Link>}
                                            {!isAdminPanelUser && (
                                                <>
                                                    <Link to="/profile" onClick={() => setDrawerOpen(false)} className="hover:opacity-60 text-fg text-sm">Profile</Link>
                                                    <Link to="/orders" onClick={() => setDrawerOpen(false)} className="hover:opacity-60 text-fg text-sm">My Orders</Link>
                                                </>
                                            )}
                                            <button onClick={handleLogout} className="text-left hover:opacity-60 text-red-500 text-sm">Logout</button>
                                        </>
                                    ) : (
                                        <>
                                            <Link to="/login" onClick={() => setDrawerOpen(false)} className="hover:opacity-60 text-fg text-sm">Sign In</Link>
                                            <Link to="/register" onClick={() => setDrawerOpen(false)} className="hover:opacity-60 text-fg text-sm">Create Account</Link>
                                        </>
                                    )}

                                    <div className="mt-6 flex flex-col gap-4">
                                        <div className="flex items-center justify-between">
                                            <span className="text-[10px] uppercase tracking-widest text-muted">Theme</span>
                                            <ThemeToggle />
                                        </div>
                                        <div className="flex items-center justify-between">
                                            <span className="text-[10px] uppercase tracking-widest text-muted">Region / Language</span>
                                            <button
                                                onClick={() => {
                                                    setDrawerOpen(false);
                                                    setTimeout(() => openModal(), 300);
                                                }}
                                                className="text-xs flex items-center gap-1 hover:opacity-60 transition-opacity"
                                            >
                                                <span>{country?.flag || '🌐'}</span>
                                                <span className="uppercase tracking-wider">{country?.code || 'US'} / {language}</span>
                                            </button>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>

                        {/* --- PANEL 2: SUBCATEGORIES --- */}
                        <div className="absolute top-0 left-full w-full h-full flex flex-col bg-surface text-fg">

                            <div className="flex flex-col border-b border-c shrink-0">
                                <div className="flex items-center justify-center h-20 lg:h-24">
                                    {/* ✅ FIX: Added truncate to prevent long category names from breaking layout */}
                                    <span className="text-lg font-serif tracking-[0.2em] uppercase text-fg truncate px-4">
                                        {activeCategory?.name || 'Category'}
                                    </span>
                                </div>

                                <div className="px-5 lg:px-10 pb-4">
                                    <button onClick={() => setActiveCategory(null)} className="flex items-center gap-1.5 hover:opacity-50 transition-opacity text-fg text-xs uppercase tracking-wider font-medium">
                                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                                            <path d="M15 18l-6-6 6-6"/>
                                        </svg>
                                        Back
                                    </button>
                                </div>
                            </div>

                            <div className="flex-1 overflow-y-auto px-8 py-6 custom-scrollbar">
                                <Link
                                    to={`/shop?category=${activeCategory?.slug}`}
                                    onClick={() => setDrawerOpen(false)}
                                    onMouseLeave={handleMouseLeave}
                                    className="block text-center bg-surface border border-c text-fg px-6 py-4 text-xs uppercase tracking-widest2 hover:border-fg transition-colors mb-8"
                                >
                                    See All {activeCategory?.name}
                                </Link>

                                <div className="flex flex-col">
                                    {(activeCategory?.subcategories || []).map(sub => (
                                        <Link
                                            key={sub.slug}
                                            to={`/shop?category=${sub.slug}`}
                                            onClick={() => setDrawerOpen(false)}
                                            onMouseEnter={(e) => handleMouseEnter(sub, e)}
                                            onMouseLeave={handleMouseLeave}
                                            className="group flex justify-between items-center py-4 pl-4 pr-2 border-b border-c hover:border-fg transition-colors"
                                        >
                                            <span className="text-xs uppercase tracking-widest2 text-fg">
                                                {sub.name}
                                            </span>
                                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-muted group-hover:text-fg transition-colors">
                                                <path d="M9 18l6-6-6-6" />
                                            </svg>
                                        </Link>
                                    ))}

                                    {(!activeCategory?.subcategories || activeCategory.subcategories.length === 0) && (
                                        <div className="text-center text-muted py-10 text-xs">
                                            Explore our full collection of {activeCategory?.name}.
                                        </div>
                                    )}
                                </div>
                            </div>
                        </div>

                    </div>
                </div>
                {/* --- FLOATING CATEGORY PREVIEW --- */}
                {hoveredCategory && drawerOpen && (
                    <div
                        className="absolute top-1/2 -translate-y-1/2 left-[85vw] sm:left-[380px] ml-4 w-[300px] bg-surface border border-c shadow-2xl p-4 animate-fade-in hidden lg:block"
                        style={{
                            pointerEvents: 'none',
                            top: `${hoverTop}px`
                        }}
                    >
                        {hoveredCategory.imageUrl ? (
                            <div className="w-full aspect-[4/3] bg-sand overflow-hidden mb-4">
                                <img
                                    src={hoveredCategory.imageUrl}
                                    alt={hoveredCategory.name}
                                    className="w-full h-full object-cover"
                                />
                            </div>
                        ) : (
                            <div className="w-full aspect-[4/3] bg-sand flex items-center justify-center mb-4">
                                <span className="text-[10px] text-muted uppercase tracking-widest2">No Image</span>
                            </div>
                        )}

                        <h4 className="text-sm font-serif text-fg mb-2 uppercase tracking-wider">
                            {hoveredCategory.name}
                        </h4>

                        <p className="text-xs text-muted leading-relaxed line-clamp-4">
                            {hoveredCategory.description || 'Discover our exclusive collection.'}
                        </p>
                    </div>
                )}
            </div>
        </>
    )
}
