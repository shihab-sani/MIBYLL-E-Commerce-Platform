import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import toast from 'react-hot-toast'
import api from '../../api/axios'
import ImageUploader from '../../components/ImageUploader'

const empty = {
    name: '', slug: '', description: '', price: '', discountPercent: 0,
    stockQuantity: 0, brand: '', active: true, featured: false,
    categoryId: '', subCategoryId: '',
    sizeType: 'CLOTHING', variants: [], images: [], disabledSizes: [],
}

export default function ProductForm() {
    const { id } = useParams()
    const navigate = useNavigate()
    const isEdit = !!id

    const [form, setForm] = useState(empty)
    const [categories, setCategories] = useState([])
    const [normalCategories, setNormalCategories] = useState([])
    const [featuredCategories, setFeaturedCategories] = useState([])
    const [loading, setLoading] = useState(isEdit)
    const [saving, setSaving] = useState(false)

    useEffect(() => {
        api.get('/admin/categories/normal-available').then(r => setNormalCategories(r.data)).catch(() => {})
        api.get('/admin/categories/featured-available').then(r => setFeaturedCategories(r.data)).catch(() => {})
    }, [])

    useEffect(() => {
        if (!isEdit) return
        api.get('/admin/products')
            .then(r => {
                const p = r.data.find(x => String(x.id) === String(id))
                if (!p) { toast.error('Product not found'); navigate('/admin/products'); return }
                setForm({
                    name: p.name, slug: p.slug, description: p.description || '',
                    price: p.price, discountPercent: p.discountPercent,
                    stockQuantity: p.stockQuantity, brand: p.brand || '',
                    active: p.active, featured: p.featured || false,
                    categoryId: p.categoryId || '', subCategoryId: '',
                    sizeType: p.sizeType || 'CLOTHING', variants: p.variants || [],
                    images: p.images || [],
                    disabledSizes: p.disabledSizes || [],
                })
            })
            .catch(() => toast.error('Failed to load product'))
            .finally(() => setLoading(false))
    }, [id, isEdit, navigate])

    const set = (k, v) => setForm(f => ({ ...f, [k]: v }))

    // --- VARIANT LOGIC ---
    const addVariant = () => {
        setForm(f => ({
            ...f,
            variants: [...f.variants, { name: '', imageUrl: '' }]
        }))
    }

    const updateVariant = (index, key, value) => {
        setForm(f => {
            const newVariants = f.variants.map((v, i) => {
                if (i === index) {
                    return { ...v, [key]: value }
                }
                return v
            })
            return { ...f, variants: newVariants }
        })
    }

    const removeVariant = (index) => {
        const newVariants = form.variants.filter((_, i) => i !== index)
        setForm(f => ({ ...f, variants: newVariants }))
    }
    // ---------------------

    const submit = async (e) => {
        e.preventDefault()
        setSaving(true)

        const finalPrice = form.featured ? 0 : Number(form.price)
        const finalStock = form.featured ? 0 : Number(form.stockQuantity)
        const finalCategoryId = form.subCategoryId || form.categoryId

        const payload = {
            name: form.name, slug: form.slug || null, description: form.description,
            price: finalPrice, discountPercent: form.featured ? 0 : Number(form.discountPercent),
            stockQuantity: finalStock, brand: form.brand,
            active: form.active, featured: form.featured,
            categoryId: finalCategoryId || null,
            images: form.images, sizeType: form.sizeType,
            variants: form.variants.filter(v => v.name.trim() !== ''),
            disabledSizes: form.disabledSizes
        }
        try {
            if (isEdit) await api.put(`/admin/products/${id}`, payload)
            else await api.post('/admin/products', payload)
            toast.success('Product saved')
            navigate('/admin/products')
        } catch (err) {
            toast.error('Save failed')
        } finally { setSaving(false) }
    }

    if (loading) return <div className="text-sm text-muted">Loading…</div>

    const displayCategories = form.featured ? featuredCategories : normalCategories
    const activeMainCategory = displayCategories.find(c => c.id === form.categoryId)
    const subcategories = activeMainCategory?.subcategories || []

    return (
        <div className="max-w-4xl space-y-8">
            <div>
                <h1 className="text-3xl font-serif text-fg">{isEdit ? 'Edit Product' : 'New Product'}</h1>
            </div>

            <form onSubmit={submit} className="space-y-6">
                {/* BASIC INFO */}
                <section className="card p-6 space-y-5">
                    <h2 className="text-[11px] uppercase tracking-widest2 text-fg">Basic Info</h2>
                    <div className="grid md:grid-cols-2 gap-5">
                        <div className="md:col-span-2">
                            <label className="label-field">Product Name *</label>
                            <input required value={form.name} onChange={e => set('name', e.target.value)} className="input-field" />
                        </div>
                        <div>
                            <label className="label-field">Brand</label>
                            <input value={form.brand} onChange={e => set('brand', e.target.value)} className="input-field" />
                        </div>
                        <div className="md:col-span-2">
                            <label className="label-field">Description</label>
                            <textarea rows="4" value={form.description} onChange={e => set('description', e.target.value)} className="input-field resize-none" />
                        </div>
                    </div>
                </section>

                {/* TYPE & ORGANISATION */}
                <section className="card p-6 space-y-5">
                    <h2 className="text-[11px] uppercase tracking-widest2 text-fg">Type & Organisation</h2>

                    <div className="grid sm:grid-cols-2 gap-4">
                        <label className={`flex flex-col gap-1 p-4 border cursor-pointer ${form.featured ? 'border-fg bg-cbord/10' : 'border-cbord'}`}>
                            <div className="flex items-center gap-2">
                                <input
                                    type="checkbox"
                                    checked={form.featured}
                                    onChange={e => {
                                        const isChecked = e.target.checked
                                        setForm(f => ({ ...f, featured: isChecked, categoryId: '', subCategoryId: '' }))
                                    }}
                                />
                                <span className="text-xs uppercase font-medium">Featured (Inquiry Only)</span>
                            </div>
                            <span className="text-[10px] text-muted">Disables pricing & limits category options</span>
                        </label>

                        <label className="flex flex-col gap-1 p-4 border border-cbord cursor-pointer">
                            <div className="flex items-center gap-2">
                                <input type="checkbox" checked={form.active} onChange={e => set('active', e.target.checked)} />
                                <span className="text-xs uppercase font-medium">Active</span>
                            </div>
                            <span className="text-[10px] text-muted">Visible to customers</span>
                        </label>
                    </div>

                    <div className="grid md:grid-cols-2 gap-5">
                        <div>
                            <label className="label-field">Main Category</label>
                            <select
                                value={form.categoryId}
                                onChange={e => setForm({ ...form, categoryId: e.target.value, subCategoryId: '' })}
                                className="input-field"
                                disabled={form.featured && displayCategories.length === 0}
                            >
                                <option value="">— None —</option>
                                {displayCategories.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
                            </select>

                            {form.featured && displayCategories.length === 0 && (
                                <p className="text-[10px] text-amber-500 mt-1">
                                    No available categories for Featured products. Please create a new category in the Categories tab.
                                </p>
                            )}
                        </div>
                        {subcategories.length > 0 && (
                            <div>
                                <label className="label-field">Subcategory</label>
                                <select value={form.subCategoryId} onChange={e => set('subCategoryId', e.target.value)} className="input-field">
                                    <option value="">— Select Subcategory (Optional) —</option>
                                    {subcategories.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
                                </select>
                            </div>
                        )}
                    </div>

                    <div>
                        <label className="label-field">Size Type</label>
                        <select value={form.sizeType} onChange={e => set('sizeType', e.target.value)} className="input-field max-w-md">
                            <option value="CLOTHING">Clothing</option>
                            <option value="SHOES">Shoes</option>
                            <option value="RINGS">Rings</option>
                            <option value="NONE">No Sizes</option>
                        </select>
                    </div>

                    {/* NEW: DISABLE SIZES SECTION */}
                    {form.sizeType !== 'NONE' && (
                        <div className="pt-2">
                            <label className="label-field">Disable Specific Sizes (Optional)</label>
                            <p className="text-[10px] text-muted mb-3">Click a size to disable it. Disabled sizes won't appear on the product page.</p>
                            <div className="flex flex-wrap gap-2">
                                {/* Generate standard sizes based on selection */}
                                {(form.sizeType === 'CLOTHING' ? ['XS', 'S', 'M', 'L', 'XL'] :
                                        form.sizeType === 'SHOES' ? ['38', '39', '40', '41', '42', '43', '44', '45'] :
                                            form.sizeType === 'RINGS' ? ['5', '6', '7', '8', '9', '10', '11', '12'] : []
                                ).map(size => {
                                    const isDisabled = form.disabledSizes.includes(size);
                                    return (
                                        <button
                                            key={size}
                                            type="button"
                                            onClick={() => {
                                                setForm(f => ({
                                                    ...f,
                                                    disabledSizes: isDisabled
                                                        ? f.disabledSizes.filter(s => s !== size)
                                                        : [...f.disabledSizes, size]
                                                }))
                                            }}
                                            className={`w-12 h-10 text-xs border transition-colors ${
                                                isDisabled
                                                    ? 'bg-red-500/10 text-red-500 border-red-500 line-through'
                                                    : 'bg-surface text-fg border-c hover:border-fg'
                                            }`}
                                        >
                                            {size}
                                        </button>
                                    );
                                })}
                            </div>
                        </div>
                    )}
                </section>

                {/* DESIGN / COLOR VARIANTS */}
                <section className="card p-6 space-y-5">
                    <div className="flex items-center justify-between border-b border-cbord pb-4">
                        <h2 className="text-[11px] uppercase tracking-widest2 text-fg">
                            Design / Color Variants
                        </h2>
                        <button
                            type="button"
                            onClick={addVariant}
                            className="text-[11px] uppercase tracking-widest2 text-fg hover:underline"
                        >
                            + Add Variant
                        </button>
                    </div>

                    {form.variants.length === 0 ? (
                        <p className="text-xs text-muted">No variants added. Add a variant if this product comes in different colors or designs.</p>
                    ) : (
                        <div className="space-y-4">
                            {form.variants.map((variant, index) => (
                                <div key={index} className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-start sm:items-end bg-cbord/5 p-4 border border-cbord relative mt-4">

                                    <div>
                                        <label className="label-field">Variant Name (e.g. Red, Floral)</label>
                                        <input
                                            value={variant.name}
                                            onChange={e => updateVariant(index, 'name', e.target.value)}
                                            className="input-field"
                                            placeholder="Name"
                                        />
                                    </div>
                                    <div>
                                        <label className="label-field">Variant Image</label>
                                        <ImageUploader
                                            value={variant.imageUrl ? [variant.imageUrl] : []}
                                            onChange={(urls) => updateVariant(index, 'imageUrl', urls[0] || '')}
                                            multiple={false}
                                        />
                                    </div>

                                    {/* Remove Button */}
                                    <button
                                        type="button"
                                        onClick={() => removeVariant(index)}
                                        className="absolute -top-2 -right-2 bg-red-600 text-white w-6 h-6 rounded-full flex items-center justify-center text-xs hover:bg-red-700 transition-colors shadow-sm"
                                        title="Remove Variant"
                                    >
                                        ×
                                    </button>
                                </div>
                            ))}
                        </div>
                    )}
                </section>

                {/* PRICING */}
                <section className={`card p-6 space-y-5 ${form.featured ? 'opacity-50 pointer-events-none' : ''}`}>
                    <h2 className="text-[11px] uppercase tracking-widest2 text-fg">
                        Pricing & Inventory {form.featured && '(Disabled for Featured items)'}
                    </h2>
                    <div className="grid md:grid-cols-3 gap-5">
                        <div>
                            <label className="label-field">Base Price (৳)</label>
                            <input type="number" disabled={form.featured} value={form.price} onChange={e => set('price', e.target.value)} className="input-field" />
                        </div>
                        <div>
                            <label className="label-field">Discount (%)</label>
                            <input type="number" disabled={form.featured} value={form.discountPercent} onChange={e => set('discountPercent', e.target.value)} className="input-field" />
                        </div>
                        <div>
                            <label className="label-field">Stock Quantity</label>
                            <input type="number" disabled={form.featured} value={form.stockQuantity} onChange={e => set('stockQuantity', e.target.value)} className="input-field" />
                        </div>
                    </div>
                </section>

                <section className="card p-6 space-y-5">
                    <h2 className="text-[11px] uppercase tracking-widest2 text-fg">Images</h2>
                    <ImageUploader value={form.images} onChange={(imgs) => set('images', imgs)} multiple />
                </section>

                <div className="flex gap-4">
                    <button type="submit" disabled={saving} className="btn-primary">Save Product</button>
                    <button type="button" onClick={() => navigate('/admin/products')} className="btn-outline">Cancel</button>
                </div>
            </form>
        </div>
    )
}
