export async function render() {
    const container = document.getElementById('app-view');

    container.innerHTML = `
        <div class="view-card">
            <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem; margin-bottom: 1rem;">
                <div>
                    <h2 style="margin: 0;">Gestión de Categorías y Subcategorías</h2>
                    <p style="margin: 0.25rem 0 0; color: var(--text-muted); font-size: 0.9rem;">Seleccioná una categoría a la izquierda para inspeccionar, arrastrá para ordenar o usá "+" para agregar.</p>
                </div>
                <div style="display: flex; gap: 0.4rem;">
                    <button class="filter-type-btn" data-type="all" style="padding: 0.35rem 0.75rem; border-radius: 6px; border: 1px solid var(--border); background: var(--accent); color: white; cursor: pointer; font-size: 0.85rem;">Todas</button>
                    <button class="filter-type-btn" data-type="expense" style="padding: 0.35rem 0.75rem; border-radius: 6px; border: 1px solid var(--border); background: transparent; color: var(--text); cursor: pointer; font-size: 0.85rem;">Gasto</button>
                    <button class="filter-type-btn" data-type="income" style="padding: 0.35rem 0.75rem; border-radius: 6px; border: 1px solid var(--border); background: transparent; color: var(--text); cursor: pointer; font-size: 0.85rem;">Ingreso</button>
                </div>
            </div>

            <div id="categorias-content" class="loading">Cargando categorías desde el servidor...</div>
        </div>
    `;

    await loadAndRenderCategories();
}

let allCategories = [];
let allTransactions = [];
let selectedTypeFilter = 'all';
let selectedCategoryUid = null;
let isAddMode = false;
let editingCategoryUid = null;

// Estado de Drag & Drop
let draggedParentUid = null;
let draggedSubUid = null;

// Estado inline para subcategorías
let isAddingSubCategory = false;
let editingSubCategoryUid = null;
let draftSubTitle = '';
let draftSubColor = '#3b82f6';
let draftSubParentUid = '';

// Estado de imagen compartida para creación/edición inline
let pendingImageBase64 = null;
let pendingImageName = null;
let pendingPreviewUrl = null;

// Borrador para crear categoría principal inline
let draftCreateTitle = '';
let draftCreateType = 'expense';
let draftCreateColor = '#3b82f6';
let draftCreateParentUid = '';

function renderCategoryVisual(icon, sizePx = 76, fontSize = '2rem') {
    if (!icon) {
        return `<span style="font-size: ${fontSize}; line-height: 1;">📁</span>`;
    }
    if (icon.startsWith('http') || icon.startsWith('/') || icon.startsWith('data:') || icon.includes('.')) {
        return `<img src="${icon}" alt="icono" draggable="false" style="width: ${sizePx}px; height: ${sizePx}px; object-fit: cover; border-radius: 12px; display: block; pointer-events: none;" />`;
    }
    return `<span style="font-size: ${fontSize}; line-height: 1; pointer-events: none;">${icon}</span>`;
}

function getParentCategoryLabel(category) {
    if (!category || !category.parent_uid) return 'Categoría padre';
    const parent = allCategories.find(c => c.uid === category.parent_uid);
    return parent ? parent.title : 'Categoría padre';
}

function clearPendingMedia() {
    pendingImageBase64 = null;
    pendingImageName = null;
    pendingPreviewUrl = null;
}

function resetSubCategoryInlineState() {
    isAddingSubCategory = false;
    editingSubCategoryUid = null;
    draftSubTitle = '';
    draftSubColor = '#3b82f6';
    draftSubParentUid = '';
}

function sortCategoriesInMemory() {
    allCategories.sort((a, b) => {
        const posA = Number.isFinite(Number(a.position)) ? Number(a.position) : 999999;
        const posB = Number.isFinite(Number(b.position)) ? Number(b.position) : 999999;
        if (posA !== posB) return posA - posB;
        return String(a.title || '').localeCompare(String(b.title || ''));
    });
}

async function persistCategoryOrder(items) {
    if (!items || items.length === 0) return;
    try {
        const res = await fetch('http://localhost:3000/api/categories/reorder', {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ items })
        });
        if (!res.ok) throw new Error('No se pudo guardar el nuevo orden');
    } catch (err) {
        console.error('Error guardando orden:', err);
        alert('Error al guardar el orden: ' + err.message);
    }
}

async function reorderParentCategories(sourceUid, targetUid) {
    if (!sourceUid || !targetUid || sourceUid === targetUid) return;

    const visibleParents = allCategories.filter(c => {
        if (c.parent_uid) return false;
        if (selectedTypeFilter === 'all') return true;
        return (c.type || 'expense') === selectedTypeFilter;
    });

    const fromIdx = visibleParents.findIndex(c => c.uid === sourceUid);
    const toIdx = visibleParents.findIndex(c => c.uid === targetUid);
    if (fromIdx === -1 || toIdx === -1) return;

    const reorderedVisible = [...visibleParents];
    const [moved] = reorderedVisible.splice(fromIdx, 1);
    reorderedVisible.splice(toIdx, 0, moved);

    // Si hay un filtro activo (ej. solo 'expense'), preservamos los slots de posición originales de ese subconjunto
    const originalPositions = visibleParents
        .map((c, idx) => (Number.isFinite(Number(c.position)) ? Number(c.position) : idx + 1))
        .sort((a, b) => a - b);

    const updates = reorderedVisible.map((cat, idx) => {
        const newPos = selectedTypeFilter === 'all' ? (idx + 1) : originalPositions[idx];
        cat.position = newPos;
        return { uid: cat.uid, position: newPos };
    });

    sortCategoriesInMemory();
    renderMasterDetailLayout();
    await persistCategoryOrder(updates);
}

async function reorderSubCategories(parentCategory, sourceSubUid, targetSubUid) {
    if (!parentCategory || !sourceSubUid || !targetSubUid || sourceSubUid === targetSubUid) return;

    const subs = allCategories.filter(c => c.parent_uid === parentCategory.uid);
    const fromIdx = subs.findIndex(c => c.uid === sourceSubUid);
    const toIdx = subs.findIndex(c => c.uid === targetSubUid);
    if (fromIdx === -1 || toIdx === -1) return;

    const reorderedSubs = [...subs];
    const [moved] = reorderedSubs.splice(fromIdx, 1);
    reorderedSubs.splice(toIdx, 0, moved);

    const updates = reorderedSubs.map((sub, idx) => {
        const newPos = idx + 1;
        sub.position = newPos;
        return { uid: sub.uid, position: newPos };
    });

    sortCategoriesInMemory();
    renderRightDetailPanel(parentCategory);
    await persistCategoryOrder(updates);
}

async function loadAndRenderCategories() {
    const contentDiv = document.getElementById('categorias-content');
    contentDiv.innerHTML = `<p class="loading">Cargando categorías...</p>`;

    try {
        const [catRes, txRes] = await Promise.all([
            fetch('http://localhost:3000/api/categories'),
            fetch('http://localhost:3000/api/transactions?limit=5000')
        ]);
        if (!catRes.ok) throw new Error('Error al conectar con la API de categorías');

        allCategories = await catRes.json();
        sortCategoriesInMemory();
        allTransactions = txRes.ok ? await txRes.json() : [];

        setupFilterButtons();
        renderMasterDetailLayout();
    } catch (error) {
        console.error('Error cargando categorías:', error);
        contentDiv.innerHTML = `<p style="color: #ef4444;">No se pudieron cargar las categorías: ${error.message}</p>`;
    }
}

function getCategoryMovementsSummary(category) {
    if (!category) return { count: 0, total: 0, movements: [] };

    const subUids = allCategories
        .filter(c => c.parent_uid === category.uid)
        .map(c => c.uid);

    const validCategoryUids = new Set([category.uid, ...subUids]);

    const matching = allTransactions
        .filter(tx => {
            const txCatUid = tx.category_uid || tx.categoryUid;
            return txCatUid && validCategoryUids.has(txCatUid);
        })
        .sort((a, b) => String(b.date || '').localeCompare(String(a.date || '')));

    const total = matching.reduce((acc, tx) => {
        const rawAmount = tx.amountInAccountCurrency ?? tx.amount ?? 0;
        const num = Number(rawAmount);
        return acc + (Number.isFinite(num) ? Math.abs(num) : 0);
    }, 0);

    return { count: matching.length, total, movements: matching };
}

function setupFilterButtons() {
    document.querySelectorAll('.filter-type-btn').forEach(btn => {
        btn.onclick = () => {
            selectedTypeFilter = btn.getAttribute('data-type') || 'all';
            document.querySelectorAll('.filter-type-btn').forEach(b => {
                const active = b.getAttribute('data-type') === selectedTypeFilter;
                b.style.background = active ? 'var(--accent)' : 'transparent';
                b.style.color = active ? 'white' : 'var(--text)';
            });
            resetSubCategoryInlineState();
            renderMasterDetailLayout();
        };
    });
}

function renderMasterDetailLayout() {
    const contentDiv = document.getElementById('categorias-content');
    const parents = allCategories.filter(c => {
        if (c.parent_uid) return false;
        if (selectedTypeFilter === 'all') return true;
        return (c.type || 'expense') === selectedTypeFilter;
    });

    if (!isAddMode && parents.length > 0 && !parents.some(p => p.uid === selectedCategoryUid)) {
        selectedCategoryUid = parents[0].uid;
    } else if (parents.length === 0 && !isAddMode) {
        selectedCategoryUid = null;
    }

    const leftItemsHtml = parents.map(cat => {
        const isSelected = !isAddMode && cat.uid === selectedCategoryUid;
        return `
            <button class="cat-left-item" data-uid="${cat.uid}" draggable="true" title="Clic para ver · Arrastrá para reordenar" style="
                position: relative;
                display: flex;
                flex-direction: column;
                align-items: center;
                gap: 0.2rem;
                padding: 0.45rem;
                border-radius: 14px;
                border: 2px solid ${isSelected ? 'var(--accent)' : 'var(--border)'};
                background: ${isSelected ? 'rgba(59, 130, 246, 0.16)' : 'rgba(15, 23, 42, 0.65)'};
                color: var(--text);
                cursor: grab;
                width: 100%;
                transition: transform 0.14s ease, border-color 0.14s ease, opacity 0.14s ease;
            ">
                <span style="position: absolute; top: 5px; right: 7px; font-size: 0.72rem; color: var(--text-muted); opacity: 0.65; pointer-events: none;">⋮⋮</span>
                <div style="width: 86px; height: 86px; display: flex; align-items: center; justify-content: center; border-radius: 12px; overflow: hidden; pointer-events: none;">
                    ${renderCategoryVisual(cat.icon, 86, '2.2rem')}
                </div>
                <span style="font-size: 0.84rem; font-weight: ${isSelected ? '700' : '500'}; text-align: center; word-break: break-word; line-height: 1.15; pointer-events: none;">${cat.title}</span>
            </button>
        `;
    }).join('');

    const plusTileHtml = `
        <button id="cat-left-plus" type="button" title="Agregar categoría principal" style="
            display: flex;
            flex-direction: column;
            align-items: center;
            justify-content: center;
            padding: 0.45rem;
            border-radius: 14px;
            border: 2px dashed ${isAddMode ? '#10b981' : 'var(--border)'};
            background: ${isAddMode ? 'rgba(16, 185, 129, 0.14)' : 'rgba(15, 23, 42, 0.4)'};
            color: ${isAddMode ? '#10b981' : 'var(--accent)'};
            cursor: pointer;
            width: 100%;
            min-height: 108px;
        ">
            <span style="font-size: 2.1rem; font-weight: bold; line-height: 1;">+</span>
        </button>
    `;

    contentDiv.innerHTML = `
        <div style="display: grid; grid-template-columns: 132px 1fr; gap: 1.25rem; align-items: start;">
            <div style="display: flex; flex-direction: column; gap: 0.65rem;">
                ${leftItemsHtml}
                ${plusTileHtml}
            </div>
            <div id="category-detail-panel" style="display: flex; flex-direction: column; gap: 1rem;"></div>
        </div>
    `;

    document.querySelectorAll('.cat-left-item').forEach(btn => {
        const uid = btn.getAttribute('data-uid');

        btn.onclick = () => {
            isAddMode = false;
            editingCategoryUid = null;
            clearPendingMedia();
            resetSubCategoryInlineState();
            selectedCategoryUid = uid;
            renderMasterDetailLayout();
        };

        btn.ondragstart = (e) => {
            draggedParentUid = uid;
            btn.style.opacity = '0.45';
            if (e.dataTransfer) {
                e.dataTransfer.effectAllowed = 'move';
                e.dataTransfer.setData('text/plain', uid);
            }
        };

        btn.ondragend = () => {
            draggedParentUid = null;
            btn.style.opacity = '1';
            document.querySelectorAll('.cat-left-item').forEach(el => {
                el.style.boxShadow = 'none';
            });
        };

        btn.ondragover = (e) => {
            if (!draggedParentUid || draggedParentUid === uid) return;
            e.preventDefault();
            if (e.dataTransfer) e.dataTransfer.dropEffect = 'move';
            btn.style.boxShadow = '0 0 0 2px #10b981';
        };

        btn.ondragleave = () => {
            btn.style.boxShadow = 'none';
        };

        btn.ondrop = async (e) => {
            e.preventDefault();
            btn.style.boxShadow = 'none';
            const sourceUid = draggedParentUid || (e.dataTransfer ? e.dataTransfer.getData('text/plain') : null);
            draggedParentUid = null;
            if (sourceUid && sourceUid !== uid) {
                await reorderParentCategories(sourceUid, uid);
            }
        };
    });

    document.getElementById('cat-left-plus').onclick = () => {
        openCreateInlineMode();
    };

    renderRightDetailPanel(parents.find(p => p.uid === selectedCategoryUid) || null);
}

function renderInlineCreateCard() {
    const parentOptions = allCategories
        .filter(c => !c.parent_uid)
        .map(p => `<option value="${p.uid}" ${draftCreateParentUid === p.uid ? 'selected' : ''}>${p.title}</option>`)
        .join('');

    return `
        <div style="background: rgba(15, 23, 42, 0.85); border: 1px solid #10b981; border-radius: var(--radius); padding: 1.25rem;">
            <form id="inline-create-form" style="display: flex; flex-direction: column; gap: 0.9rem;">
                <div style="display: flex; align-items: center; gap: 1rem; flex-wrap: wrap;">
                    <input type="file" id="inline-create-image-input" accept="image/*" style="display: none;">
                    <button id="btn-pick-create-image" type="button" title="Seleccionar imagen" style="
                        width: 80px;
                        height: 80px;
                        padding: 0;
                        border-radius: 14px;
                        border: 2px dashed #10b981;
                        background: rgba(255,255,255,0.03);
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        cursor: pointer;
                        overflow: hidden;
                    ">
                        ${renderCategoryVisual(pendingPreviewUrl, 80, '2rem')}
                    </button>

                    <div style="flex: 1; min-width: 200px; display: flex; flex-direction: column; gap: 0.45rem;">
                        <label style="font-size: 0.78rem; color: var(--text-muted);">Nueva categoría (tocá la imagen para elegirla)</label>
                        <input type="text" id="inline-create-title" value="${draftCreateTitle}" placeholder="Nombre de la categoría" required style="width: 100%; padding: 0.45rem 0.6rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 1rem;">
                    </div>
                </div>

                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 0.75rem;">
                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Tipo</label>
                        <select id="inline-create-type" style="width: 100%; padding: 0.45rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                            <option value="expense" ${draftCreateType === 'expense' ? 'selected' : ''}>Gasto</option>
                            <option value="income" ${draftCreateType === 'income' ? 'selected' : ''}>Ingreso</option>
                        </select>
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Color</label>
                        <input type="color" id="inline-create-color" value="${draftCreateColor}" style="width: 100%; height: 36px; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); cursor: pointer;">
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Categoría padre</label>
                        <select id="inline-create-parent" style="width: 100%; padding: 0.45rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                            <option value="" ${!draftCreateParentUid ? 'selected' : ''}>Categoría padre</option>
                            ${parentOptions}
                        </select>
                    </div>
                </div>

                <div style="display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 0.25rem;">
                    <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.45rem 0.9rem; border-radius: 6px; cursor: pointer; font-weight: 600;">Guardar</button>
                    <button id="btn-cancel-inline-create" type="button" style="background: #64748b; color: white; border: none; padding: 0.45rem 0.9rem; border-radius: 6px; cursor: pointer;">Cancelar</button>
                </div>
            </form>
        </div>
    `;
}

function renderCategoryDataCard(category) {
    const isEditing = editingCategoryUid === category.uid;
    const typeLabel = (category.type || 'expense') === 'income' ? 'Ingreso' : 'Gasto';
    const typeColor = (category.type || 'expense') === 'income' ? '#10b981' : '#ef4444';
    const parentLabel = getParentCategoryLabel(category);

    if (!isEditing) {
        return `
            <div style="background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.25rem;">
                <div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap;">
                    <div style="display: flex; align-items: center; gap: 0.9rem;">
                        <div style="width: 72px; height: 72px; display: flex; align-items: center; justify-content: center; border-radius: 12px; background: rgba(255,255,255,0.03); border: 1px solid var(--border); overflow: hidden;">
                            ${renderCategoryVisual(category.icon, 72, '1.9rem')}
                        </div>
                        <div>
                            <h3 style="margin: 0; color: var(--text); font-size: 1.2rem;">${category.title}</h3>
                            <div style="display: flex; align-items: center; gap: 0.6rem; margin-top: 0.35rem; font-size: 0.85rem; color: var(--text-muted); flex-wrap: wrap;">
                                <span style="color: ${typeColor}; font-weight: 600;">${typeLabel}</span>
                                ${category.color ? `<span>• Color: <strong style="color:${category.color}">${category.color}</strong></span>` : ''}
                                <span>• ${parentLabel}</span>
                            </div>
                        </div>
                    </div>
                    <div style="display: flex; gap: 0.5rem;">
                        <button id="btn-edit-selected" type="button" style="background: #3b82f6; color: white; border: none; padding: 0.4rem 0.8rem; border-radius: 6px; cursor: pointer; font-size: 0.85rem;">Editar</button>
                        <button id="btn-delete-selected" type="button" style="background: #ef4444; color: white; border: none; padding: 0.4rem 0.8rem; border-radius: 6px; cursor: pointer; font-size: 0.85rem;">Eliminar</button>
                    </div>
                </div>
            </div>
        `;
    }

    const activeVisual = pendingPreviewUrl || category.icon;
    const parentOptions = allCategories
        .filter(c => !c.parent_uid && c.uid !== category.uid)
        .map(p => `<option value="${p.uid}" ${category.parent_uid === p.uid ? 'selected' : ''}>${p.title}</option>`)
        .join('');

    return `
        <div style="background: rgba(15, 23, 42, 0.85); border: 1px solid var(--accent); border-radius: var(--radius); padding: 1.25rem;">
            <form id="inline-edit-form" style="display: flex; flex-direction: column; gap: 0.9rem;">
                <div style="display: flex; align-items: center; gap: 1rem; flex-wrap: wrap;">
                    <input type="file" id="inline-image-input" accept="image/*" style="display: none;">
                    <button id="btn-pick-inline-image" type="button" title="Cambiar imagen" style="
                        width: 80px;
                        height: 80px;
                        padding: 0;
                        border-radius: 14px;
                        border: 2px dashed var(--accent);
                        background: rgba(255,255,255,0.03);
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        cursor: pointer;
                        overflow: hidden;
                    ">
                        ${renderCategoryVisual(activeVisual, 80, '2rem')}
                    </button>

                    <div style="flex: 1; min-width: 200px; display: flex; flex-direction: column; gap: 0.45rem;">
                        <label style="font-size: 0.78rem; color: var(--text-muted);">Nombre (tocá la imagen para cambiarla)</label>
                        <input type="text" id="inline-cat-title" value="${category.title || ''}" required style="width: 100%; padding: 0.45rem 0.6rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 1rem;">
                    </div>
                </div>

                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 0.75rem;">
                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Tipo</label>
                        <select id="inline-cat-type" style="width: 100%; padding: 0.45rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                            <option value="expense" ${(category.type || 'expense') === 'expense' ? 'selected' : ''}>Gasto</option>
                            <option value="income" ${category.type === 'income' ? 'selected' : ''}>Ingreso</option>
                        </select>
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Color</label>
                        <input type="color" id="inline-cat-color" value="${category.color || '#3b82f6'}" style="width: 100%; height: 36px; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); cursor: pointer;">
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Categoría padre</label>
                        <select id="inline-cat-parent" style="width: 100%; padding: 0.45rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                            <option value="" ${!category.parent_uid ? 'selected' : ''}>Categoría padre</option>
                            ${parentOptions}
                        </select>
                    </div>
                </div>

                <div style="display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 0.25rem;">
                    <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.45rem 0.9rem; border-radius: 6px; cursor: pointer; font-weight: 600;">Guardar</button>
                    <button id="btn-cancel-inline-edit" type="button" style="background: #64748b; color: white; border: none; padding: 0.45rem 0.9rem; border-radius: 6px; cursor: pointer;">Cancelar</button>
                </div>
            </form>
        </div>
    `;
}

function renderSubCategoriesSection(parentCategory, subs) {
    const tilesHtml = subs.map(sub => {
        const isEditingSub = editingSubCategoryUid === sub.uid;
        return `
            <button class="subcat-tile" data-uid="${sub.uid}" draggable="true" type="button" title="Clic para editar · Arrastrá para reordenar" style="
                position: relative;
                display: flex;
                flex-direction: column;
                align-items: center;
                gap: 0.2rem;
                padding: 0.4rem;
                width: 88px;
                min-height: 92px;
                border-radius: 12px;
                border: 2px solid ${isEditingSub ? 'var(--accent)' : 'var(--border)'};
                background: ${isEditingSub ? 'rgba(59, 130, 246, 0.16)' : 'rgba(15, 23, 42, 0.8)'};
                color: var(--text);
                cursor: grab;
                transition: transform 0.14s ease, border-color 0.14s ease, opacity 0.14s ease;
            ">
                <span style="position: absolute; top: 4px; right: 6px; font-size: 0.68rem; color: var(--text-muted); opacity: 0.65; pointer-events: none;">⋮⋮</span>
                <div style="width: 64px; height: 64px; display: flex; align-items: center; justify-content: center; border-radius: 10px; overflow: hidden; pointer-events: none;">
                    ${renderCategoryVisual(sub.icon, 64, '1.7rem')}
                </div>
                <span style="font-size: 0.78rem; font-weight: ${isEditingSub ? '700' : '500'}; text-align: center; word-break: break-word; line-height: 1.15; pointer-events: none;">${sub.title}</span>
            </button>
        `;
    }).join('');

    const subPlusTileHtml = `
        <button id="btn-subcat-plus" type="button" title="Agregar subcategoría" style="
            display: flex;
            align-items: center;
            justify-content: center;
            padding: 0.4rem;
            width: 88px;
            min-height: 92px;
            border-radius: 12px;
            border: 2px dashed ${isAddingSubCategory ? '#10b981' : 'var(--border)'};
            background: ${isAddingSubCategory ? 'rgba(16, 185, 129, 0.14)' : 'rgba(15, 23, 42, 0.45)'};
            color: ${isAddingSubCategory ? '#10b981' : 'var(--accent)'};
            cursor: pointer;
        ">
            <span style="font-size: 1.7rem; font-weight: bold; line-height: 1;">+</span>
        </button>
    `;

    let subInlineEditorHtml = '';
    if (isAddingSubCategory) {
        subInlineEditorHtml = `
            <form id="subcat-inline-form" data-mode="create" style="margin-top: 0.9rem; padding: 1rem; border-radius: 10px; border: 1px solid #10b981; background: rgba(9, 13, 22, 0.75); display: flex; flex-direction: column; gap: 0.8rem;">
                <div style="display: flex; align-items: center; gap: 0.85rem; flex-wrap: wrap;">
                    <input type="file" id="subcat-image-input" accept="image/*" style="display: none;">
                    <button id="btn-pick-subcat-image" type="button" title="Seleccionar imagen de subcategoría" style="
                        width: 64px;
                        height: 64px;
                        padding: 0;
                        border-radius: 12px;
                        border: 2px dashed #10b981;
                        background: rgba(255,255,255,0.03);
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        cursor: pointer;
                        overflow: hidden;
                    ">
                        ${renderCategoryVisual(pendingPreviewUrl, 64, '1.7rem')}
                    </button>

                    <div style="flex: 1; min-width: 180px;">
                        <label style="display: block; font-size: 0.76rem; color: var(--text-muted); margin-bottom: 0.25rem;">Nueva subcategoría en ${parentCategory.title}</label>
                        <input type="text" id="subcat-inline-title" value="${draftSubTitle}" placeholder="Nombre de subcategoría" required style="width: 100%; padding: 0.45rem 0.6rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                    </div>

                    <div style="width: 110px;">
                        <label style="display: block; font-size: 0.76rem; color: var(--text-muted); margin-bottom: 0.25rem;">Color</label>
                        <input type="color" id="subcat-inline-color" value="${draftSubColor}" style="width: 100%; height: 36px; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); cursor: pointer;">
                    </div>
                </div>

                <div style="display: flex; justify-content: flex-end; gap: 0.5rem;">
                    <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.4rem 0.85rem; border-radius: 6px; cursor: pointer; font-weight: 600; font-size: 0.85rem;">Guardar</button>
                    <button id="btn-cancel-subcat-inline" type="button" style="background: #64748b; color: white; border: none; padding: 0.4rem 0.85rem; border-radius: 6px; cursor: pointer; font-size: 0.85rem;">Cancelar</button>
                </div>
            </form>
        `;
    } else if (editingSubCategoryUid) {
        const sub = allCategories.find(c => c.uid === editingSubCategoryUid);
        if (sub) {
            const activeSubVisual = pendingPreviewUrl || sub.icon;
            const parentOptions = allCategories
                .filter(c => !c.parent_uid)
                .map(p => `<option value="${p.uid}" ${(draftSubParentUid || sub.parent_uid) === p.uid ? 'selected' : ''}>${p.title}</option>`)
                .join('');

            subInlineEditorHtml = `
                <form id="subcat-inline-form" data-mode="edit" data-uid="${sub.uid}" style="margin-top: 0.9rem; padding: 1rem; border-radius: 10px; border: 1px solid var(--accent); background: rgba(9, 13, 22, 0.75); display: flex; flex-direction: column; gap: 0.8rem;">
                    <div style="display: flex; align-items: center; gap: 0.85rem; flex-wrap: wrap;">
                        <input type="file" id="subcat-image-input" accept="image/*" style="display: none;">
                        <button id="btn-pick-subcat-image" type="button" title="Cambiar imagen de subcategoría" style="
                            width: 64px;
                            height: 64px;
                            padding: 0;
                            border-radius: 12px;
                            border: 2px dashed var(--accent);
                            background: rgba(255,255,255,0.03);
                            display: flex;
                            align-items: center;
                            justify-content: center;
                            cursor: pointer;
                            overflow: hidden;
                        ">
                            ${renderCategoryVisual(activeSubVisual, 64, '1.7rem')}
                        </button>

                        <div style="flex: 1; min-width: 180px;">
                            <label style="display: block; font-size: 0.76rem; color: var(--text-muted); margin-bottom: 0.25rem;">Editar subcategoría</label>
                            <input type="text" id="subcat-inline-title" value="${draftSubTitle || sub.title || ''}" required style="width: 100%; padding: 0.45rem 0.6rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                        </div>

                        <div style="width: 110px;">
                            <label style="display: block; font-size: 0.76rem; color: var(--text-muted); margin-bottom: 0.25rem;">Color</label>
                            <input type="color" id="subcat-inline-color" value="${draftSubColor || sub.color || '#3b82f6'}" style="width: 100%; height: 36px; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); cursor: pointer;">
                        </div>

                        <div style="min-width: 160px;">
                            <label style="display: block; font-size: 0.76rem; color: var(--text-muted); margin-bottom: 0.25rem;">Categoría padre</label>
                            <select id="subcat-inline-parent" style="width: 100%; padding: 0.45rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                                <option value="">Categoría padre</option>
                                ${parentOptions}
                            </select>
                        </div>
                    </div>

                    <div style="display: flex; justify-content: space-between; align-items: center; gap: 0.5rem; flex-wrap: wrap;">
                        <button id="btn-delete-subcat-inline" data-uid="${sub.uid}" type="button" style="background: #ef4444; color: white; border: none; padding: 0.4rem 0.8rem; border-radius: 6px; cursor: pointer; font-size: 0.85rem;">Eliminar</button>
                        <div style="display: flex; gap: 0.5rem;">
                            <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.4rem 0.85rem; border-radius: 6px; cursor: pointer; font-weight: 600; font-size: 0.85rem;">Guardar</button>
                            <button id="btn-cancel-subcat-inline" type="button" style="background: #64748b; color: white; border: none; padding: 0.4rem 0.85rem; border-radius: 6px; cursor: pointer; font-size: 0.85rem;">Cancelar</button>
                        </div>
                    </div>
                </form>
            `;
        }
    }

    return `
        <div style="background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.25rem;">
            <div style="display: flex; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.75rem; flex-wrap: wrap;">
                <h4 style="margin: 0; color: var(--text); font-size: 1rem;">Subcategorías (${subs.length})</h4>
                ${subs.length > 1 ? `<span style="font-size: 0.76rem; color: var(--text-muted);">Arrastrá las fichas para ordenar</span>` : ''}
            </div>
            <div style="display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: stretch;">
                ${tilesHtml}
                ${subPlusTileHtml}
            </div>
            ${subInlineEditorHtml}
        </div>
    `;
}

function renderRightDetailPanel(category) {
    const panel = document.getElementById('category-detail-panel');
    if (!panel) return;

    if (isAddMode) {
        panel.innerHTML = renderInlineCreateCard();
        bindInlineCreateEvents();
        return;
    }

    if (!category) {
        panel.innerHTML = `
            <div style="background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.25rem;">
                <p style="margin: 0; color: var(--text-muted);">No hay categorías para mostrar en este filtro. Usá "+" para agregar.</p>
            </div>
        `;
        return;
    }

    const subs = allCategories.filter(c => c.parent_uid === category.uid);
    const { count, total, movements } = getCategoryMovementsSummary(category);
    const formattedTotal = total.toLocaleString('es-AR', {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });

    const movementsRowsHtml = movements.length === 0
        ? `<p style="margin: 0.75rem 0 0; color: var(--text-muted); font-size: 0.85rem;">No hay movimientos en esta categoría.</p>`
        : `
            <div style="margin-top: 0.85rem; display: flex; flex-direction: column; gap: 0.45rem; max-height: 260px; overflow-y: auto;">
                ${movements.map(tx => {
                    const rawAmount = Number(tx.amountInAccountCurrency ?? tx.amount ?? 0);
                    const amountFmt = Math.abs(rawAmount).toLocaleString('es-AR', {
                        minimumFractionDigits: 2,
                        maximumFractionDigits: 2
                    });
                    const dateStr = (tx.date || '').slice(0, 10);
                    const label = tx.comment || tx.category_title || tx.categoryTitle || 'Movimiento';
                    return `
                        <div style="display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; padding: 0.5rem 0.65rem; border-radius: 8px; background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); font-size: 0.85rem;">
                            <div style="min-width: 0;">
                                <div style="color: var(--text); font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${label}</div>
                                <div style="color: var(--text-muted); font-size: 0.76rem;">${dateStr}</div>
                            </div>
                            <div style="color: var(--text); font-weight: 600; white-space: nowrap;">$ ${amountFmt}</div>
                        </div>
                    `;
                }).join('')}
            </div>
        `;

    panel.innerHTML = `
        ${renderCategoryDataCard(category)}
        ${renderSubCategoriesSection(category, subs)}

        <div style="background: rgba(15, 23, 42, 0.45); border: 1px dashed var(--border); border-radius: var(--radius); padding: 1.25rem;">
            <div style="display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; flex-wrap: wrap;">
                <div>
                    <h4 style="margin: 0 0 0.25rem; color: var(--text); font-size: 1rem;">Movimientos vinculados</h4>
                    <p style="margin: 0; color: var(--text-muted); font-size: 0.85rem;">${count} movimiento(s) en categoría y subcategorías</p>
                </div>
                <div style="font-size: 1.15rem; font-weight: 700; color: var(--text);">
                    $ ${formattedTotal}
                </div>
            </div>
            ${movementsRowsHtml}
        </div>
    `;

    bindRightPanelEvents(category);
}

function syncDraftCreateValues() {
    const titleEl = document.getElementById('inline-create-title');
    const typeEl = document.getElementById('inline-create-type');
    const colorEl = document.getElementById('inline-create-color');
    const parentEl = document.getElementById('inline-create-parent');
    if (titleEl) draftCreateTitle = titleEl.value;
    if (typeEl) draftCreateType = typeEl.value;
    if (colorEl) draftCreateColor = colorEl.value;
    if (parentEl) draftCreateParentUid = parentEl.value;
}

function syncDraftSubValues() {
    const titleEl = document.getElementById('subcat-inline-title');
    const colorEl = document.getElementById('subcat-inline-color');
    const parentEl = document.getElementById('subcat-inline-parent');
    if (titleEl) draftSubTitle = titleEl.value;
    if (colorEl) draftSubColor = colorEl.value;
    if (parentEl) draftSubParentUid = parentEl.value;
}

function bindInlineCreateEvents() {
    const btnPickImg = document.getElementById('btn-pick-create-image');
    const fileInput = document.getElementById('inline-create-image-input');
    const btnCancel = document.getElementById('btn-cancel-inline-create');
    const createForm = document.getElementById('inline-create-form');

    if (btnPickImg && fileInput) {
        btnPickImg.onclick = () => {
            syncDraftCreateValues();
            fileInput.click();
        };
        fileInput.onchange = async () => {
            const file = fileInput.files && fileInput.files[0];
            if (!file) return;
            syncDraftCreateValues();
            pendingImageName = file.name;
            pendingImageBase64 = await toBase64(file);
            pendingPreviewUrl = pendingImageBase64;
            renderRightDetailPanel(null);
        };
    }

    if (btnCancel) {
        btnCancel.onclick = () => {
            isAddMode = false;
            draftCreateTitle = '';
            draftCreateParentUid = '';
            clearPendingMedia();
            renderMasterDetailLayout();
        };
    }

    if (createForm) {
        createForm.onsubmit = async (e) => {
            e.preventDefault();
            const title = document.getElementById('inline-create-title').value.trim();
            const type = document.getElementById('inline-create-type').value;
            const color = document.getElementById('inline-create-color').value;
            const parent_uid = document.getElementById('inline-create-parent').value;

            const payload = {
                title,
                type,
                color,
                parent_uid,
                imageBase64: pendingImageBase64,
                imageName: pendingImageName
            };

            try {
                const res = await fetch('http://localhost:3000/api/categories', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });
                if (!res.ok) throw new Error('Error al crear la categoría');

                isAddMode = false;
                draftCreateTitle = '';
                draftCreateParentUid = '';
                clearPendingMedia();
                if (!parent_uid) {
                    selectedCategoryUid = null;
                }
                await loadAndRenderCategories();
            } catch (err) {
                alert('Error: ' + err.message);
            }
        };
    }
}

function bindSubCategoryEvents(parentCategory) {
    const btnSubPlus = document.getElementById('btn-subcat-plus');
    if (btnSubPlus) {
        btnSubPlus.onclick = () => {
            editingSubCategoryUid = null;
            isAddingSubCategory = true;
            draftSubTitle = '';
            draftSubColor = parentCategory.color || '#3b82f6';
            draftSubParentUid = parentCategory.uid;
            clearPendingMedia();
            renderRightDetailPanel(parentCategory);
        };
    }

    document.querySelectorAll('.subcat-tile').forEach(tile => {
        const subUid = tile.getAttribute('data-uid');

        tile.onclick = () => {
            const sub = allCategories.find(c => c.uid === subUid);
            if (!sub) return;

            if (editingSubCategoryUid === subUid) {
                editingSubCategoryUid = null;
                clearPendingMedia();
            } else {
                isAddingSubCategory = false;
                editingSubCategoryUid = subUid;
                draftSubTitle = sub.title || '';
                draftSubColor = sub.color || '#3b82f6';
                draftSubParentUid = sub.parent_uid || parentCategory.uid;
                clearPendingMedia();
            }
            renderRightDetailPanel(parentCategory);
        };

        tile.ondragstart = (e) => {
            draggedSubUid = subUid;
            tile.style.opacity = '0.45';
            if (e.dataTransfer) {
                e.dataTransfer.effectAllowed = 'move';
                e.dataTransfer.setData('text/plain', subUid);
            }
        };

        tile.ondragend = () => {
            draggedSubUid = null;
            tile.style.opacity = '1';
            document.querySelectorAll('.subcat-tile').forEach(el => {
                el.style.boxShadow = 'none';
            });
        };

        tile.ondragover = (e) => {
            if (!draggedSubUid || draggedSubUid === subUid) return;
            e.preventDefault();
            if (e.dataTransfer) e.dataTransfer.dropEffect = 'move';
            tile.style.boxShadow = '0 0 0 2px #10b981';
        };

        tile.ondragleave = () => {
            tile.style.boxShadow = 'none';
        };

        tile.ondrop = async (e) => {
            e.preventDefault();
            tile.style.boxShadow = 'none';
            const sourceSubUid = draggedSubUid || (e.dataTransfer ? e.dataTransfer.getData('text/plain') : null);
            draggedSubUid = null;
            if (sourceSubUid && sourceSubUid !== subUid) {
                await reorderSubCategories(parentCategory, sourceSubUid, subUid);
            }
        };
    });

    const btnPickSubImg = document.getElementById('btn-pick-subcat-image');
    const subFileInput = document.getElementById('subcat-image-input');
    if (btnPickSubImg && subFileInput) {
        btnPickSubImg.onclick = () => {
            syncDraftSubValues();
            subFileInput.click();
        };
        subFileInput.onchange = async () => {
            const file = subFileInput.files && subFileInput.files[0];
            if (!file) return;
            syncDraftSubValues();
            pendingImageName = file.name;
            pendingImageBase64 = await toBase64(file);
            pendingPreviewUrl = pendingImageBase64;
            renderRightDetailPanel(parentCategory);
        };
    }

    const btnCancelSub = document.getElementById('btn-cancel-subcat-inline');
    if (btnCancelSub) {
        btnCancelSub.onclick = () => {
            resetSubCategoryInlineState();
            clearPendingMedia();
            renderRightDetailPanel(parentCategory);
        };
    }

    const btnDeleteSub = document.getElementById('btn-delete-subcat-inline');
    if (btnDeleteSub) {
        btnDeleteSub.onclick = async () => {
            const subUid = btnDeleteSub.getAttribute('data-uid');
            if (!confirm('¿Estás seguro de eliminar esta subcategoría?')) return;
            try {
                const res = await fetch(`http://localhost:3000/api/categories/${subUid}`, {
                    method: 'DELETE'
                });
                if (!res.ok) throw new Error('Error al eliminar la subcategoría');
                resetSubCategoryInlineState();
                clearPendingMedia();
                await loadAndRenderCategories();
            } catch (err) {
                alert('Error al eliminar: ' + err.message);
            }
        };
    }

    const subForm = document.getElementById('subcat-inline-form');
    if (subForm) {
        subForm.onsubmit = async (e) => {
            e.preventDefault();
            const mode = subForm.getAttribute('data-mode');
            const title = document.getElementById('subcat-inline-title').value.trim();
            const color = document.getElementById('subcat-inline-color').value;
            const parentSelect = document.getElementById('subcat-inline-parent');
            const parent_uid = parentSelect ? parentSelect.value : parentCategory.uid;

            try {
                if (mode === 'create') {
                    const payload = {
                        title,
                        type: parentCategory.type || 'expense',
                        color,
                        parent_uid: parentCategory.uid,
                        imageBase64: pendingImageBase64,
                        imageName: pendingImageName
                    };
                    const res = await fetch('http://localhost:3000/api/categories', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify(payload)
                    });
                    if (!res.ok) throw new Error('Error al crear la subcategoría');
                } else {
                    const subUid = subForm.getAttribute('data-uid');
                    const payload = {
                        title,
                        type: parentCategory.type || 'expense',
                        color,
                        parent_uid,
                        ...(pendingImageBase64 ? { imageBase64: pendingImageBase64, imageName: pendingImageName } : {})
                    };
                    const res = await fetch(`http://localhost:3000/api/categories/${subUid}`, {
                        method: 'PUT',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify(payload)
                    });
                    if (!res.ok) throw new Error('Error al actualizar la subcategoría');
                }

                resetSubCategoryInlineState();
                clearPendingMedia();
                await loadAndRenderCategories();
            } catch (err) {
                alert('Error: ' + err.message);
            }
        };
    }
}

function bindRightPanelEvents(category) {
    const btnEdit = document.getElementById('btn-edit-selected');
    if (btnEdit) {
        btnEdit.onclick = () => {
            editingCategoryUid = category.uid;
            resetSubCategoryInlineState();
            clearPendingMedia();
            renderRightDetailPanel(category);
        };
    }

    const btnDelete = document.getElementById('btn-delete-selected');
    if (btnDelete) {
        btnDelete.onclick = () => deleteCategoryByUid(category.uid);
    }

    const btnPickImg = document.getElementById('btn-pick-inline-image');
    const fileInput = document.getElementById('inline-image-input');
    if (btnPickImg && fileInput) {
        btnPickImg.onclick = () => fileInput.click();
        fileInput.onchange = async () => {
            const file = fileInput.files && fileInput.files[0];
            if (!file) return;
            pendingImageName = file.name;
            pendingImageBase64 = await toBase64(file);
            pendingPreviewUrl = pendingImageBase64;
            renderRightDetailPanel(category);
        };
    }

    const btnCancelEdit = document.getElementById('btn-cancel-inline-edit');
    if (btnCancelEdit) {
        btnCancelEdit.onclick = () => {
            editingCategoryUid = null;
            clearPendingMedia();
            renderRightDetailPanel(category);
        };
    }

    const editForm = document.getElementById('inline-edit-form');
    if (editForm) {
        editForm.onsubmit = async (e) => {
            e.preventDefault();
            const title = document.getElementById('inline-cat-title').value.trim();
            const type = document.getElementById('inline-cat-type').value;
            const color = document.getElementById('inline-cat-color').value;
            const parent_uid = document.getElementById('inline-cat-parent').value;

            const payload = {
                title,
                type,
                color,
                parent_uid,
                ...(pendingImageBase64 ? { imageBase64: pendingImageBase64, imageName: pendingImageName } : {})
            };

            try {
                const res = await fetch(`http://localhost:3000/api/categories/${category.uid}`, {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });
                if (!res.ok) throw new Error('Error al guardar los cambios de la categoría');

                editingCategoryUid = null;
                clearPendingMedia();
                await loadAndRenderCategories();
            } catch (err) {
                alert('Error: ' + err.message);
            }
        };
    }

    bindSubCategoryEvents(category);
}

function openCreateInlineMode() {
    isAddMode = true;
    editingCategoryUid = null;
    resetSubCategoryInlineState();
    clearPendingMedia();
    draftCreateTitle = '';
    draftCreateParentUid = '';
    draftCreateColor = '#3b82f6';
    draftCreateType = (selectedTypeFilter === 'expense' || selectedTypeFilter === 'income')
        ? selectedTypeFilter
        : 'expense';

    renderMasterDetailLayout();
}

async function deleteCategoryByUid(uid) {
    if (!confirm('¿Estás seguro de eliminar esta categoría?')) return;
    try {
        const res = await fetch(`http://localhost:3000/api/categories/${uid}`, {
            method: 'DELETE'
        });
        if (!res.ok) throw new Error('Error al eliminar');
        if (selectedCategoryUid === uid) selectedCategoryUid = null;
        if (editingCategoryUid === uid) editingCategoryUid = null;
        resetSubCategoryInlineState();
        await loadAndRenderCategories();
    } catch (err) {
        alert('Error al eliminar: ' + err.message);
    }
}

function toBase64(file) {
    return new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.readAsDataURL(file);
        reader.onload = () => resolve(reader.result);
        reader.onerror = error => reject(error);
    });
}