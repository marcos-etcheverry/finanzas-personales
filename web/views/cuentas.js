export async function render() {
    const container = document.getElementById('app-view');

    container.innerHTML = `
        <div class="view-card">
            <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem; margin-bottom: 1rem;">
                <div>
                    <h2 style="margin: 0;">Gestión de Cuentas y Saldos</h2>
                    <p style="margin: 0.25rem 0 0; color: var(--text-muted); font-size: 0.9rem;">Seleccioná una cuenta a la izquierda, arrastrá para ordenar o usá "+" para agregar.</p>
                </div>
                <div style="display: flex; gap: 0.4rem; flex-wrap: wrap;">
                    <button class="filter-acc-btn" data-filter="all" style="padding: 0.35rem 0.75rem; border-radius: 6px; border: 1px solid var(--border); background: var(--accent); color: white; cursor: pointer; font-size: 0.85rem;">Todas</button>
                    <button class="filter-acc-btn" data-filter="included" style="padding: 0.35rem 0.75rem; border-radius: 6px; border: 1px solid var(--border); background: transparent; color: var(--text); cursor: pointer; font-size: 0.85rem;">En balance</button>
                    <button class="filter-acc-btn" data-filter="excluded" style="padding: 0.35rem 0.75rem; border-radius: 6px; border: 1px solid var(--border); background: transparent; color: var(--text); cursor: pointer; font-size: 0.85rem;">Excluidas</button>
                </div>
            </div>

            <div id="cuentas-content" class="loading">Cargando cuentas desde el servidor...</div>
        </div>
    `;

    await cargarCuentas();
}

let allAccounts = [];
let selectedBalanceFilter = 'all'; // 'all' | 'included' | 'excluded'
let selectedAccountUid = null;
let isCreatingAccount = false;
let editingAccountUid = null;
let draggedAccountUid = null;

// Borradores y media inline
let draftName = '';
let draftCurrency = 'ARS';
let draftBalance = '0';
let draftColor = '#3b82f6';
let draftIncludeBalance = true;

let pendingImageBase64 = null;
let pendingImageName = null;
let pendingPreviewUrl = null;

function getAccountId(acc) {
    return acc.id || acc.uid;
}

function getAccountName(acc) {
    return acc.name || acc.title || 'Cuenta';
}

function getAccountCurrency(acc) {
    return acc.currency || acc.currencyCode || 'ARS';
}

function getAccountBalance(acc) {
    return acc.balance !== undefined ? acc.balance : (acc.balance_cents || 0);
}

function renderAccountVisual(icon, sizePx = 44, fontSize = '1.25rem') {
    if (!icon) {
        return `<span style="font-size: ${fontSize}; line-height: 1; pointer-events: none;">💼</span>`;
    }
    const src = icon.startsWith('http') || icon.startsWith('/') || icon.startsWith('data:')
        ? icon
        : `http://localhost:3000/${icon}`;
    if (icon.startsWith('http') || icon.startsWith('/') || icon.startsWith('data:') || icon.includes('uploads/') || icon.includes('.')) {
        return `<img src="${src}" alt="logo" draggable="false" style="width: ${sizePx}px; height: ${sizePx}px; object-fit: cover; border-radius: 8px; display: block; pointer-events: none;" />`;
    }
    return `<span style="font-size: ${fontSize}; line-height: 1; pointer-events: none;">${icon}</span>`;
}

function clearPendingMedia() {
    pendingImageBase64 = null;
    pendingImageName = null;
    pendingPreviewUrl = null;
}

function sortAccountsInMemory() {
    allAccounts.sort((a, b) => {
        const posA = Number.isFinite(Number(a.position)) ? Number(a.position) : 999999;
        const posB = Number.isFinite(Number(b.position)) ? Number(b.position) : 999999;
        if (posA !== posB) return posA - posB;
        return getAccountName(a).localeCompare(getAccountName(b));
    });
}

async function persistAccountPositions(updates) {
    for (const item of updates) {
        const res = await fetch(`http://localhost:3000/api/accounts/${item.uid}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ position: item.position })
        });
        if (!res.ok) {
            const errData = await res.json().catch(() => ({}));
            throw new Error(errData.error || 'Falló la actualización de orden');
        }
    }
}

async function reorderAccounts(sourceUid, targetUid) {
    if (!sourceUid || !targetUid || sourceUid === targetUid) return;

    const visible = getFilteredAccounts();
    const fromIdx = visible.findIndex(a => getAccountId(a) === sourceUid);
    const toIdx = visible.findIndex(a => getAccountId(a) === targetUid);
    if (fromIdx === -1 || toIdx === -1) return;

    const reordered = [...visible];
    const [moved] = reordered.splice(fromIdx, 1);
    reordered.splice(toIdx, 0, moved);

    const originalSlots = visible
        .map((a, idx) => (Number.isFinite(Number(a.position)) ? Number(a.position) : idx + 1))
        .sort((x, y) => x - y);

    const updates = reordered.map((acc, idx) => {
        const newPos = selectedBalanceFilter === 'all' ? (idx + 1) : originalSlots[idx];
        acc.position = newPos;
        return { uid: getAccountId(acc), position: newPos };
    });

    sortAccountsInMemory();
    renderMasterDetail();

    try {
        await persistAccountPositions(updates);
    } catch (err) {
        alert(`Error al reordenar: ${err.message}`);
        await cargarCuentas();
    }
}

async function stepAccountOrder(uid, delta) {
    const visible = getFilteredAccounts();
    const idx = visible.findIndex(a => getAccountId(a) === uid);
    if (idx === -1) return;
    const targetIdx = idx + delta;
    if (targetIdx < 0 || targetIdx >= visible.length) return;
    await reorderAccounts(uid, getAccountId(visible[targetIdx]));
}

function getFilteredAccounts() {
    return allAccounts.filter(acc => {
        const included = acc.include_in_balance !== 0;
        if (selectedBalanceFilter === 'included') return included;
        if (selectedBalanceFilter === 'excluded') return !included;
        return true;
    });
}

function setupBalanceFilterButtons() {
    document.querySelectorAll('.filter-acc-btn').forEach(btn => {
        btn.onclick = () => {
            selectedBalanceFilter = btn.getAttribute('data-filter') || 'all';
            document.querySelectorAll('.filter-acc-btn').forEach(b => {
                const active = b.getAttribute('data-filter') === selectedBalanceFilter;
                b.style.background = active ? 'var(--accent)' : 'transparent';
                b.style.color = active ? 'white' : 'var(--text)';
            });
            isCreatingAccount = false;
            editingAccountUid = null;
            clearPendingMedia();
            renderMasterDetail();
        };
    });
}

async function cargarCuentas() {
    const contentDiv = document.getElementById('cuentas-content');
    try {
        const response = await fetch('http://localhost:3000/api/accounts');
        if (!response.ok) throw new Error('Error al conectar con la API de cuentas');

        allAccounts = await response.json();
        sortAccountsInMemory();
        setupBalanceFilterButtons();
        renderMasterDetail();
    } catch (error) {
        console.error('Error cargando cuentas:', error);
        contentDiv.innerHTML = `<p style="color: #ef4444;">No se pudieron cargar las cuentas: ${error.message}</p>`;
    }
}

function renderMasterDetail() {
    const contentDiv = document.getElementById('cuentas-content');
    const filtered = getFilteredAccounts();

    if (!isCreatingAccount && filtered.length > 0 && !filtered.some(a => getAccountId(a) === selectedAccountUid)) {
        selectedAccountUid = getAccountId(filtered[0]);
    } else if (filtered.length === 0 && !isCreatingAccount) {
        selectedAccountUid = null;
    }

    const leftCardsHtml = filtered.map((acc, index) => {
        const uid = getAccountId(acc);
        const name = getAccountName(acc);
        const currency = getAccountCurrency(acc);
        const symbol = currency === 'USD' ? 'U$S' : '$';
        const balanceFmt = Number(getAccountBalance(acc)).toLocaleString('es-AR', {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
        });
        const color = acc.color || '#3b82f6';
        const included = acc.include_in_balance !== 0;
        const pos = acc.position !== undefined ? acc.position : index + 1;
        const isSelected = !isCreatingAccount && uid === selectedAccountUid;

        return `
            <div class="acc-compact-card" data-uid="${uid}" draggable="true" title="Clic para inspeccionar · Arrastrá para ordenar" style="
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 0.65rem;
                padding: 0.7rem 0.85rem;
                border-radius: 12px;
                border: 2px solid ${isSelected ? 'var(--accent)' : 'var(--border)'};
                border-left: 4px solid ${color};
                background: ${isSelected ? 'rgba(59, 130, 246, 0.16)' : 'rgba(15, 23, 42, 0.65)'};
                cursor: grab;
                transition: transform 0.14s ease, border-color 0.14s ease, opacity 0.14s ease;
            ">
                <div style="display: flex; align-items: center; gap: 0.65rem; min-width: 0; pointer-events: none;">
                    <div style="width: 42px; height: 42px; border-radius: 8px; background: rgba(255,255,255,0.04); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                        ${renderAccountVisual(acc.icon, 42, '1.25rem')}
                    </div>
                    <div style="min-width: 0;">
                        <div style="font-weight: ${isSelected ? '700' : '600'}; font-size: 0.92rem; color: var(--text-main); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">
                            ${name}
                        </div>
                        <div style="display: flex; align-items: center; gap: 0.4rem; margin-top: 0.15rem; font-size: 0.75rem; color: var(--text-muted);">
                            <span style="background: rgba(255,255,255,0.08); padding: 0.05rem 0.35rem; border-radius: 4px;">${currency}</span>
                            <span>#${pos}</span>
                            ${included ? '' : `<span style="color: #f59e0b;">• Excluida</span>`}
                        </div>
                    </div>
                </div>

                <div style="display: flex; align-items: center; gap: 0.45rem; flex-shrink: 0;">
                    <div style="text-align: right; font-weight: 700; font-size: 0.9rem; color: var(--text-main); white-space: nowrap; pointer-events: none;">
                        ${symbol} ${balanceFmt}
                    </div>
                    <span style="font-size: 0.75rem; color: var(--text-muted); opacity: 0.7; pointer-events: none;">⋮⋮</span>
                </div>
            </div>
        `;
    }).join('');

    const addCompactCardHtml = `
        <button id="acc-left-plus" type="button" style="
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 0.45rem;
            width: 100%;
            padding: 0.75rem;
            border-radius: 12px;
            border: 2px dashed ${isCreatingAccount ? '#10b981' : 'var(--border)'};
            background: ${isCreatingAccount ? 'rgba(16, 185, 129, 0.14)' : 'rgba(15, 23, 42, 0.4)'};
            color: ${isCreatingAccount ? '#10b981' : 'var(--accent)'};
            cursor: pointer;
            font-weight: 600;
            font-size: 0.9rem;
        ">
            <span style="font-size: 1.35rem; line-height: 1;">+</span>
            <span>Nueva Cuenta</span>
        </button>
    `;

    contentDiv.innerHTML = `
        <div style="display: grid; grid-template-columns: minmax(260px, 340px) 1fr; gap: 1.25rem; align-items: start;">
            <div style="display: flex; flex-direction: column; gap: 0.6rem;">
                ${leftCardsHtml}
                ${addCompactCardHtml}
            </div>
            <div id="account-detail-panel" style="display: flex; flex-direction: column; gap: 1rem;"></div>
        </div>
    `;

    document.querySelectorAll('.acc-compact-card').forEach(card => {
        const uid = card.getAttribute('data-uid');

        card.onclick = () => {
            isCreatingAccount = false;
            editingAccountUid = null;
            clearPendingMedia();
            selectedAccountUid = uid;
            renderMasterDetail();
        };

        card.ondragstart = (e) => {
            draggedAccountUid = uid;
            card.style.opacity = '0.45';
            if (e.dataTransfer) {
                e.dataTransfer.effectAllowed = 'move';
                e.dataTransfer.setData('text/plain', uid);
            }
        };

        card.ondragend = () => {
            draggedAccountUid = null;
            card.style.opacity = '1';
            document.querySelectorAll('.acc-compact-card').forEach(el => {
                el.style.boxShadow = 'none';
            });
        };

        card.ondragover = (e) => {
            if (!draggedAccountUid || draggedAccountUid === uid) return;
            e.preventDefault();
            if (e.dataTransfer) e.dataTransfer.dropEffect = 'move';
            card.style.boxShadow = '0 0 0 2px #10b981';
        };

        card.ondragleave = () => {
            card.style.boxShadow = 'none';
        };

        card.ondrop = async (e) => {
            e.preventDefault();
            card.style.boxShadow = 'none';
            const sourceUid = draggedAccountUid || (e.dataTransfer ? e.dataTransfer.getData('text/plain') : null);
            draggedAccountUid = null;
            if (sourceUid && sourceUid !== uid) {
                await reorderAccounts(sourceUid, uid);
            }
        };
    });

    document.getElementById('acc-left-plus').onclick = () => {
        isCreatingAccount = true;
        editingAccountUid = null;
        clearPendingMedia();
        draftName = '';
        draftCurrency = 'ARS';
        draftBalance = '0';
        draftColor = '#3b82f6';
        draftIncludeBalance = true;
        renderMasterDetail();
    };

    renderRightAccountPanel(filtered.find(a => getAccountId(a) === selectedAccountUid) || null);
}

function renderInlineCreateAccountCard() {
    return `
        <div style="background: rgba(15, 23, 42, 0.85); border: 1px solid #10b981; border-radius: var(--radius); padding: 1.25rem;">
            <form id="acc-create-form" style="display: flex; flex-direction: column; gap: 0.9rem;">
                <div style="display: flex; align-items: center; gap: 1rem; flex-wrap: wrap;">
                    <input type="file" id="acc-create-img-input" accept="image/*" style="display: none;">
                    <button id="btn-pick-acc-create-img" type="button" title="Seleccionar logotipo" style="
                        width: 72px;
                        height: 72px;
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
                        ${renderAccountVisual(pendingPreviewUrl, 72, '1.8rem')}
                    </button>

                    <div style="flex: 1; min-width: 200px;">
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Nueva cuenta (tocá el cuadro para elegir logotipo)</label>
                        <input type="text" id="acc-create-name" value="${draftName}" required placeholder="Ej. Efectivo ARS" style="width: 100%; padding: 0.5rem 0.65rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 1rem;">
                    </div>
                </div>

                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 0.75rem;">
                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Moneda</label>
                        <select id="acc-create-currency" style="width: 100%; padding: 0.5rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                            <option value="ARS" ${draftCurrency === 'ARS' ? 'selected' : ''}>ARS ($)</option>
                            <option value="USD" ${draftCurrency === 'USD' ? 'selected' : ''}>USD (U$S)</option>
                        </select>
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Saldo Inicial</label>
                        <input type="number" step="0.01" id="acc-create-balance" value="${draftBalance}" required style="width: 100%; padding: 0.5rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Color</label>
                        <input type="color" id="acc-create-color" value="${draftColor}" style="width: 100%; height: 38px; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); cursor: pointer;">
                    </div>
                </div>

                <label style="display: flex; align-items: center; gap: 0.5rem; font-size: 0.85rem; color: var(--text-main); cursor: pointer;">
                    <input type="checkbox" id="acc-create-include" ${draftIncludeBalance ? 'checked' : ''} style="width: 17px; height: 17px; accent-color: var(--accent);">
                    <span>Incluir en balance total</span>
                </label>

                <div style="display: flex; justify-content: flex-end; gap: 0.5rem;">
                    <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.45rem 0.95rem; border-radius: 6px; cursor: pointer; font-weight: 600;">Guardar Cuenta</button>
                    <button id="btn-cancel-acc-create" type="button" style="background: #64748b; color: white; border: none; padding: 0.45rem 0.95rem; border-radius: 6px; cursor: pointer;">Cancelar</button>
                </div>
            </form>
        </div>
    `;
}

function renderRightAccountPanel(acc) {
    const panel = document.getElementById('account-detail-panel');
    if (!panel) return;

    if (isCreatingAccount) {
        panel.innerHTML = renderInlineCreateAccountCard();
        bindAccountCreateEvents();
        return;
    }

    if (!acc) {
        panel.innerHTML = `
            <div style="background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.25rem;">
                <p style="margin: 0; color: var(--text-muted);">No hay cuentas para este filtro. Usá "+ Nueva Cuenta" para crear una.</p>
            </div>
        `;
        return;
    }

    const uid = getAccountId(acc);
    const name = getAccountName(acc);
    const currency = getAccountCurrency(acc);
    const symbol = currency === 'USD' ? 'U$S' : '$';
    const balanceVal = getAccountBalance(acc);
    const balanceFmt = Number(balanceVal).toLocaleString('es-AR', {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
    const color = acc.color || '#3b82f6';
    const included = acc.include_in_balance !== 0;
    const pos = acc.position !== undefined ? acc.position : 1;
    const type = acc.type || 'cash';
    const isCard = type === 'credit_card' || type === 'TARJETA';
    const isEditing = editingAccountUid === uid;

    if (!isEditing) {
        panel.innerHTML = `
            <div style="background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); border-left: 4px solid ${color}; border-radius: var(--radius); padding: 1.25rem;">
                <div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap;">
                    <div style="display: flex; align-items: center; gap: 0.9rem;">
                        <div style="width: 64px; height: 64px; border-radius: 12px; background: rgba(255,255,255,0.04); border: 1px solid var(--border); display: flex; align-items: center; justify-content: center; overflow: hidden;">
                            ${renderAccountVisual(acc.icon, 64, '1.75rem')}
                        </div>
                        <div>
                            <h3 style="margin: 0; font-size: 1.2rem; color: var(--text-main);">${name}</h3>
                            <div style="display: flex; align-items: center; gap: 0.55rem; margin-top: 0.3rem; font-size: 0.84rem; color: var(--text-muted); flex-wrap: wrap;">
                                <span style="font-weight: 700; color: var(--text-main);">${symbol} ${balanceFmt}</span>
                                <span>• ${currency}</span>
                                <span>• Orden #${pos}</span>
                                <span>• Tipo: ${type}</span>
                                ${included
                                    ? `<span style="color: #34d399;">• En balance</span>`
                                    : `<span style="color: #f59e0b;">• Excluida del balance</span>`}
                            </div>
                        </div>
                    </div>

                    <div style="display: flex; align-items: center; gap: 0.4rem; flex-wrap: wrap;">
                        <button id="btn-acc-up" type="button" title="Subir" style="background: rgba(255,255,255,0.05); border: 1px solid var(--border); color: white; cursor: pointer; padding: 0.38rem 0.6rem; border-radius: 6px; font-size: 0.8rem;">▲</button>
                        <button id="btn-acc-down" type="button" title="Bajar" style="background: rgba(255,255,255,0.05); border: 1px solid var(--border); color: white; cursor: pointer; padding: 0.38rem 0.6rem; border-radius: 6px; font-size: 0.8rem;">▼</button>
                        <button id="btn-acc-edit" type="button" style="background: #3b82f6; color: white; border: none; padding: 0.4rem 0.8rem; border-radius: 6px; cursor: pointer; font-size: 0.85rem; font-weight: 500;">Editar</button>
                        <button id="btn-acc-delete" type="button" style="background: #ef4444; color: white; border: none; padding: 0.4rem 0.8rem; border-radius: 6px; cursor: pointer; font-size: 0.85rem; font-weight: 500;">Eliminar</button>
                    </div>
                </div>
            </div>
        `;
    } else {
        const activeVisual = pendingPreviewUrl || acc.icon;
        panel.innerHTML = `
            <div style="background: rgba(15, 23, 42, 0.85); border: 1px solid var(--accent); border-radius: var(--radius); padding: 1.25rem;">
                <form id="acc-edit-form" style="display: flex; flex-direction: column; gap: 0.9rem;">
                    <div style="display: flex; align-items: center; gap: 1rem; flex-wrap: wrap;">
                        <input type="file" id="acc-edit-img-input" accept="image/*" style="display: none;">
                        <button id="btn-pick-acc-edit-img" type="button" title="Cambiar logotipo" style="
                            width: 72px;
                            height: 72px;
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
                            ${renderAccountVisual(activeVisual, 72, '1.8rem')}
                        </button>

                        <div style="flex: 1; min-width: 200px;">
                            <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Nombre de la cuenta (tocá el cuadro para cambiar imagen)</label>
                            <input type="text" id="acc-edit-name" value="${name}" required style="width: 100%; padding: 0.5rem 0.65rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 1rem;">
                        </div>
                    </div>

                    <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 0.75rem;">
                        <div>
                            <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Moneda</label>
                            <select id="acc-edit-currency" style="width: 100%; padding: 0.5rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                                <option value="ARS" ${currency === 'ARS' ? 'selected' : ''}>ARS ($)</option>
                                <option value="USD" ${currency === 'USD' ? 'selected' : ''}>USD (U$S)</option>
                            </select>
                        </div>

                        <div>
                            <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Saldo</label>
                            <input type="number" step="0.01" id="acc-edit-balance" value="${balanceVal}" required style="width: 100%; padding: 0.5rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); color: var(--text);">
                        </div>

                        <div>
                            <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Color</label>
                            <input type="color" id="acc-edit-color" value="${color}" style="width: 100%; height: 38px; border-radius: 6px; border: 1px solid var(--border); background: var(--bg); cursor: pointer;">
                        </div>
                    </div>

                    <label style="display: flex; align-items: center; gap: 0.5rem; font-size: 0.85rem; color: var(--text-main); cursor: pointer;">
                        <input type="checkbox" id="acc-edit-include" ${included ? 'checked' : ''} style="width: 17px; height: 17px; accent-color: var(--accent);">
                        <span>Incluir en balance total</span>
                    </label>

                    <div style="display: flex; justify-content: flex-end; gap: 0.5rem;">
                        <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.45rem 0.95rem; border-radius: 6px; cursor: pointer; font-weight: 600;">Guardar</button>
                        <button id="btn-cancel-acc-edit" type="button" style="background: #64748b; color: white; border: none; padding: 0.45rem 0.95rem; border-radius: 6px; cursor: pointer;">Cancelar</button>
                    </div>
                </form>
            </div>
        `;
    }

    bindRightAccountEvents(acc, uid, isCard);
}

function syncCreateDraft() {
    const n = document.getElementById('acc-create-name');
    const c = document.getElementById('acc-create-currency');
    const b = document.getElementById('acc-create-balance');
    const col = document.getElementById('acc-create-color');
    const inc = document.getElementById('acc-create-include');
    if (n) draftName = n.value;
    if (c) draftCurrency = c.value;
    if (b) draftBalance = b.value;
    if (col) draftColor = col.value;
    if (inc) draftIncludeBalance = inc.checked;
}

function bindAccountCreateEvents() {
    const btnPick = document.getElementById('btn-pick-acc-create-img');
    const inputFile = document.getElementById('acc-create-img-input');
    const btnCancel = document.getElementById('btn-cancel-acc-create');
    const form = document.getElementById('acc-create-form');

    if (btnPick && inputFile) {
        btnPick.onclick = () => {
            syncCreateDraft();
            inputFile.click();
        };
        inputFile.onchange = async () => {
            const file = inputFile.files && inputFile.files[0];
            if (!file) return;
            syncCreateDraft();
            pendingImageName = file.name;
            pendingImageBase64 = await toBase64(file);
            pendingPreviewUrl = pendingImageBase64;
            renderRightAccountPanel(null);
        };
    }

    if (btnCancel) {
        btnCancel.onclick = () => {
            isCreatingAccount = false;
            clearPendingMedia();
            renderMasterDetail();
        };
    }

    if (form) {
        form.onsubmit = async (e) => {
            e.preventDefault();
            const name = document.getElementById('acc-create-name').value.trim();
            const currency = document.getElementById('acc-create-currency').value;
            const balance = Number(document.getElementById('acc-create-balance').value);
            const color = document.getElementById('acc-create-color').value;
            const include_in_balance = document.getElementById('acc-create-include').checked ? 1 : 0;

            try {
                const res = await fetch('http://localhost:3000/api/accounts', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        name,
                        type: 'cash',
                        currency,
                        balance,
                        color,
                        include_in_balance,
                        imageBase64: pendingImageBase64,
                        imageName: pendingImageName
                    })
                });
                if (!res.ok) throw new Error('Error al guardar la cuenta');

                const created = await res.json().catch(() => null);
                if (created && (created.id || created.uid)) {
                    selectedAccountUid = created.id || created.uid;
                }
                isCreatingAccount = false;
                clearPendingMedia();
                await cargarCuentas();
            } catch (err) {
                alert(`Error: ${err.message}`);
            }
        };
    }
}

function bindRightAccountEvents(acc, uid, isCard) {
    const btnUp = document.getElementById('btn-acc-up');
    const btnDown = document.getElementById('btn-acc-down');
    const btnEdit = document.getElementById('btn-acc-edit');
    const btnDelete = document.getElementById('btn-acc-delete');

    if (btnUp) btnUp.onclick = () => stepAccountOrder(uid, -1);
    if (btnDown) btnDown.onclick = () => stepAccountOrder(uid, 1);

    if (btnEdit) {
        btnEdit.onclick = () => {
            if (isCard) {
                window.location.hash = `#/tarjetas?edit=${uid}`;
                return;
            }
            editingAccountUid = uid;
            clearPendingMedia();
            renderRightAccountPanel(acc);
        };
    }

    if (btnDelete) {
        btnDelete.onclick = async () => {
            if (!confirm('¿Estás seguro de que deseas eliminar esta cuenta?')) return;
            try {
                const res = await fetch(`http://localhost:3000/api/accounts/${uid}`, {
                    method: 'DELETE'
                });
                if (!res.ok) {
                    const errData = await res.json().catch(() => ({}));
                    throw new Error(errData.error || 'Error al eliminar la cuenta');
                }
                if (selectedAccountUid === uid) selectedAccountUid = null;
                editingAccountUid = null;
                await cargarCuentas();
            } catch (err) {
                alert(`No se pudo eliminar: ${err.message}`);
            }
        };
    }

    const btnPickEdit = document.getElementById('btn-pick-acc-edit-img');
    const inputEditFile = document.getElementById('acc-edit-img-input');
    if (btnPickEdit && inputEditFile) {
        btnPickEdit.onclick = () => inputEditFile.click();
        inputEditFile.onchange = async () => {
            const file = inputEditFile.files && inputEditFile.files[0];
            if (!file) return;
            pendingImageName = file.name;
            pendingImageBase64 = await toBase64(file);
            pendingPreviewUrl = pendingImageBase64;
            renderRightAccountPanel(acc);
        };
    }

    const btnCancelEdit = document.getElementById('btn-cancel-acc-edit');
    if (btnCancelEdit) {
        btnCancelEdit.onclick = () => {
            editingAccountUid = null;
            clearPendingMedia();
            renderRightAccountPanel(acc);
        };
    }

    const editForm = document.getElementById('acc-edit-form');
    if (editForm) {
        editForm.onsubmit = async (e) => {
            e.preventDefault();
            const name = document.getElementById('acc-edit-name').value.trim();
            const currency = document.getElementById('acc-edit-currency').value;
            const balance = Number(document.getElementById('acc-edit-balance').value);
            const color = document.getElementById('acc-edit-color').value;
            const include_in_balance = document.getElementById('acc-edit-include').checked ? 1 : 0;

            try {
                const res = await fetch(`http://localhost:3000/api/accounts/${uid}`, {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        name,
                        type: acc.type || 'cash',
                        currency,
                        balance,
                        color,
                        include_in_balance,
                        ...(pendingImageBase64 ? { imageBase64: pendingImageBase64, imageName: pendingImageName } : {})
                    })
                });
                if (!res.ok) throw new Error('Error al guardar la cuenta');

                editingAccountUid = null;
                clearPendingMedia();
                await cargarCuentas();
            } catch (err) {
                alert(`Error: ${err.message}`);
            }
        };
    }
}

function toBase64(file) {
    return new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(reader.result);
        reader.onerror = error => reject(error);
        reader.readAsDataURL(file);
    });
}