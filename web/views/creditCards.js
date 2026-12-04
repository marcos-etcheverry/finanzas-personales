export async function render() {
    const container = document.getElementById('app-view');

    container.innerHTML = `
        <div class="view-card" style="display: flex; flex-direction: column; gap: 1.5rem;">
            <!-- CABECERA PRINCIPAL -->
            <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem; background: rgba(15, 23, 42, 0.6); padding: 1.25rem 1.5rem; border: 1px solid var(--border); border-radius: var(--radius); backdrop-filter: blur(8px);">
                <div>
                    <h2 style="margin: 0; font-size: 1.4rem; display: flex; align-items: center; gap: 0.5rem;">
                        💳 Tarjetas & Proyección de Cuotas
                    </h2>
                    <p style="margin: 0.25rem 0 0 0; color: var(--text-muted); font-size: 0.85rem;">
                        Gestión centralizada de límites, fechas de cierre, resúmenes y compromisos futuros. Arrastrá tarjetas para ordenar.
                    </p>
                </div>
                <button id="btn-nueva-tarjeta" type="button" style="background: linear-gradient(135deg, #3b82f6 0%, #1d4ed8 100%); color: white; border: none; padding: 0.65rem 1.25rem; border-radius: var(--radius); cursor: pointer; font-weight: 600; font-size: 0.85rem; box-shadow: 0 4px 12px rgba(59, 130, 246, 0.3); transition: all 0.2s ease;">
                    + Nueva Tarjeta
                </button>
            </div>

            <!-- PANEL INLINE DE CREACIÓN / EDICIÓN DE TARJETA -->
            <div id="card-form-container" style="display: none;"></div>

            <!-- TARJETAS ACTIVAS -->
            <div>
                <h3 style="font-size: 1rem; color: var(--text-muted); margin-bottom: 0.75rem; text-transform: uppercase; letter-spacing: 0.05em;">Mis Tarjetas</h3>
                <div id="cards-content">
                    <p class="loading">Cargando tarjetas desde el servidor...</p>
                </div>
            </div>

            <!-- SECCIÓN 2: PROYECCIÓN Y ESTADO DE RESÚMENES -->
            <div style="background: rgba(15, 23, 42, 0.4); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.5rem;">
                <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 1.25rem;">
                    <div>
                        <h3 style="margin: 0; font-size: 1.1rem; color: var(--text-main);">Proyección y Estado de Cuotas Futuras</h3>
                        <p style="color: var(--text-muted); font-size: 0.85rem; margin: 0.2rem 0 0 0;">
                            Control mensual de resúmenes liquidados vs. compromisos pendientes. Haz clic en un periodo para ver su detalle abajo.
                        </p>
                    </div>
                </div>

                <div id="projections-container" style="display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 1rem;">
                    <p style="text-align: center; color: var(--text-muted); grid-column: 1 / -1;">Cargando proyecciones...</p>
                </div>
            </div>

            <!-- SECCIÓN COLAPSIBLE: HISTORIAL DE RESÚMENES PAGADOS -->
            <div style="background: rgba(15, 23, 42, 0.4); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.5rem;">
                <div style="display: flex; justify-content: space-between; align-items: center; cursor: pointer;" id="btn-toggle-history">
                    <div>
                        <h3 style="margin: 0; font-size: 1.1rem; color: var(--text-main); display: flex; align-items: center; gap: 0.5rem;">
                            📂 Historial de Resúmenes Pagados <span id="history-toggle-icon" style="font-size: 0.8rem; color: var(--text-muted);">▼</span>
                        </h3>
                        <p style="color: var(--text-muted); font-size: 0.85rem; margin: 0.2rem 0 0 0;">
                            Auditoría de meses anteriores ya liquidados por tarjeta (Haz clic para expandir / ocultar).
                        </p>
                    </div>
                </div>

                <div id="history-collapsible-content" style="display: none; margin-top: 1.25rem; border-top: 1px dashed var(--border); padding-top: 1.25rem;">
                    <div style="display: flex; justify-content: flex-end; margin-bottom: 1rem;">
                        <select id="filter-history-card" style="padding: 0.5rem; background: var(--bg-primary); border: 1px solid var(--border); color: var(--text-main); border-radius: 6px; font-size: 0.85rem;">
                            <option value="">Todas las tarjetas</option>
                        </select>
                    </div>
                    <div id="history-container" style="display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 1rem;">
                        <p style="text-align: center; color: var(--text-muted); grid-column: 1 / -1;">Cargando historial...</p>
                    </div>
                </div>
            </div>

            <!-- SECCIÓN 3: DETALLE INFERIOR DE GASTOS DEL RESUMEN SELECCIONADO -->
            <div id="summary-detail-section" style="background: rgba(15, 23, 42, 0.6); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.5rem; display: none;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem;">
                    <h3 id="detail-section-title" style="margin: 0; font-size: 1.1rem; color: #60a5fa;">
                        🔍 Detalle de Resumen Seleccionado
                    </h3>
                    <button id="btn-close-detail" style="background: transparent; color: var(--text-muted); border: none; cursor: pointer; font-size: 1rem;">✕ Cerrar</button>
                </div>
                <div id="summary-detail-content">
                    <p style="color: var(--text-muted); text-align: center; margin: 0;">Selecciona un resumen arriba para ver sus cuotas y gastos detallados.</p>
                </div>
            </div>
        </div>

        <!-- MODAL DE PAGO DE RESUMEN -->
        <div id="payment-modal" style="display: none; position: fixed; top: 0; left: 0; width: 100%; height: 100%; background: rgba(0,0,0,0.7); backdrop-filter: blur(4px); z-index: 1000; justify-content: center; align-items: center;">
            <div style="background: rgba(15, 23, 42, 0.95); border: 1px solid var(--border); border-radius: var(--radius); padding: 2rem; width: 100%; max-width: 400px; box-shadow: 0 10px 25px rgba(0,0,0,0.5);">
                <h3 style="margin-top: 0; color: #60a5fa; margin-bottom: 1rem;">💳 Pagar Resumen de Tarjeta</h3>
                <form id="payment-form" style="display: flex; flex-direction: column; gap: 1rem;">
                    <input type="hidden" id="pay-card-uid">
                    <input type="hidden" id="pay-month">
                    <input type="hidden" id="pay-amount-raw">
                    <div>
                        <label style="display: block; font-size: 0.8rem; color: var(--text-muted); margin-bottom: 0.3rem;">Periodo del Resumen:</label>
                        <input type="text" id="pay-month-display" readonly style="width: 100%; padding: 0.5rem; background: var(--bg-primary); border: 1px solid var(--border); color: var(--text-main); border-radius: 6px;">
                    </div>
                    <div>
                        <label style="display: block; font-size: 0.8rem; color: var(--text-muted); margin-bottom: 0.3rem;">Monto Total:</label>
                        <input type="text" id="pay-amount-display" readonly style="width: 100%; padding: 0.5rem; background: var(--bg-primary); border: 1px solid var(--border); font-weight: bold; color: #34d399; border-radius: 6px;">
                    </div>
                    <div>
                        <label style="display: block; font-size: 0.8rem; color: var(--text-muted); margin-bottom: 0.3rem;">Fecha de Pago:</label>
                        <input type="date" id="pay-date" required style="width: 100%; padding: 0.5rem; background: var(--bg-primary); border: 1px solid var(--border); color: var(--text-main); border-radius: 6px;">
                    </div>
                    <div>
                        <label style="display: block; font-size: 0.8rem; color: var(--text-muted); margin-bottom: 0.3rem;">Pagar desde (Cuenta Origen):</label>
                        <select id="pay-from-account" required style="width: 100%; padding: 0.5rem; background: var(--bg-primary); border: 1px solid var(--border); color: var(--text-main); border-radius: 6px;">
                            <option value="">-- Selecciona cuenta de pago --</option>
                        </select>
                    </div>
                    <div style="display: flex; gap: 0.5rem; justify-content: flex-end; margin-top: 1rem;">
                        <button type="button" id="btn-cancel-pay" style="background: #475569; color: white; border: none; padding: 0.6rem 1rem; border-radius: 6px; cursor: pointer;">Cancelar</button>
                        <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.6rem 1.2rem; border-radius: 6px; cursor: pointer; font-weight: 600;">Confirmar y Pagar</button>
                    </div>
                </form>
            </div>
        </div>
    `;

    await loadCards();
    await loadProjections();
    await loadHistory();
    configurarEventosTarjetas();
    configurarModalPago();
    configurarColapsableHistorial();
}

function configurarColapsableHistorial() {
    const btnToggle = document.getElementById('btn-toggle-history');
    const content = document.getElementById('history-collapsible-content');
    const icon = document.getElementById('history-toggle-icon');

    if (btnToggle && content) {
        btnToggle.onclick = () => {
            if (content.style.display === 'none') {
                content.style.display = 'block';
                icon.textContent = '▲';
            } else {
                content.style.display = 'none';
                icon.textContent = '▼';
            }
        };
    }
}

let cachedCreditCards = [];
let draggedCardUid = null;

// Estado inline del formulario de tarjeta
let cardFormMode = null; // null | 'create' | 'edit'
let cardFormData = {
    id: '',
    name: '',
    currency: 'ARS',
    closing_day: '',
    due_day: '',
    color: '#3b82f6',
    existingIcon: ''
};
let pendingCardImageBase64 = null;
let pendingCardImageName = null;
let pendingCardPreviewUrl = null;

function clearPendingCardMedia() {
    pendingCardImageBase64 = null;
    pendingCardImageName = null;
    pendingCardPreviewUrl = null;
}

function renderCardLogoPreview(source, sizePx = 72) {
    if (!source) {
        return `<span style="font-size: 1.8rem; line-height: 1; pointer-events: none;">💳</span>`;
    }
    const src = source.startsWith('http') || source.startsWith('/') || source.startsWith('data:')
        ? source
        : `http://localhost:3000/${source}`;
    return `<img src="${src}" alt="Logo tarjeta" draggable="false" style="width: ${sizePx}px; height: ${sizePx}px; object-fit: cover; border-radius: 10px; display: block; pointer-events: none;" />`;
}

function renderInlineCardForm() {
    const container = document.getElementById('card-form-container');
    if (!container) return;

    if (!cardFormMode) {
        container.style.display = 'none';
        container.innerHTML = '';
        return;
    }

    const isEdit = cardFormMode === 'edit';
    const accentBorder = isEdit ? '#3b82f6' : '#10b981';
    const activePreview = pendingCardPreviewUrl || cardFormData.existingIcon;

    container.style.display = 'block';
    container.innerHTML = `
        <div style="background: rgba(15, 23, 42, 0.88); border: 1px solid ${accentBorder}; border-radius: var(--radius); padding: 1.25rem; box-shadow: 0 8px 28px rgba(0,0,0,0.35);">
            <form id="cc-inline-form" style="display: flex; flex-direction: column; gap: 0.9rem;">
                <div style="display: flex; align-items: center; gap: 1rem; flex-wrap: wrap;">
                    <input type="file" id="cc-inline-img-input" accept="image/*" style="display: none;">
                    <button id="btn-pick-cc-img" type="button" title="Tocá para elegir o cambiar logotipo" style="
                        width: 72px;
                        height: 72px;
                        padding: 0;
                        border-radius: 12px;
                        border: 2px dashed ${accentBorder};
                        background: rgba(255,255,255,0.03);
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        cursor: pointer;
                        overflow: hidden;
                        flex-shrink: 0;
                    ">
                        ${renderCardLogoPreview(activePreview, 72)}
                    </button>

                    <div style="flex: 1; min-width: 210px;">
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">
                            ${isEdit ? `Editando tarjeta (tocá el cuadro para cambiar logotipo)` : `Nueva tarjeta (tocá el cuadro para elegir logotipo)`}
                        </label>
                        <input type="text" id="cc-inline-name" value="${cardFormData.name}" required placeholder="Ej. Visa Galicia" style="width: 100%; padding: 0.5rem 0.65rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg-primary); color: var(--text-main); font-size: 1rem;">
                    </div>
                </div>

                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 0.75rem;">
                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Moneda</label>
                        <select id="cc-inline-currency" style="width: 100%; padding: 0.5rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg-primary); color: var(--text-main);">
                            <option value="ARS" ${cardFormData.currency === 'ARS' ? 'selected' : ''}>ARS ($)</option>
                            <option value="USD" ${cardFormData.currency === 'USD' ? 'selected' : ''}>USD (US$)</option>
                        </select>
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Día de Cierre</label>
                        <input type="number" id="cc-inline-closing" min="1" max="31" value="${cardFormData.closing_day}" placeholder="Ej. 22" style="width: 100%; padding: 0.5rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg-primary); color: var(--text-main);">
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Día de Vencimiento</label>
                        <input type="number" id="cc-inline-due" min="1" max="31" value="${cardFormData.due_day}" placeholder="Ej. 3" style="width: 100%; padding: 0.5rem; border-radius: 6px; border: 1px solid var(--border); background: var(--bg-primary); color: var(--text-main);">
                    </div>

                    <div>
                        <label style="display: block; font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.25rem;">Color Distintivo</label>
                        <input type="color" id="cc-inline-color" value="${cardFormData.color}" style="width: 100%; height: 38px; padding: 2px; border-radius: 6px; border: 1px solid var(--border); background: var(--bg-primary); cursor: pointer;">
                    </div>
                </div>

                <div style="display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 0.25rem;">
                    <button type="submit" style="background: #10b981; color: white; border: none; padding: 0.45rem 0.95rem; border-radius: 6px; cursor: pointer; font-weight: 600;">
                        ${isEdit ? 'Actualizar Tarjeta' : 'Guardar Tarjeta'}
                    </button>
                    <button id="btn-cancel-cc-inline" type="button" style="background: #64748b; color: white; border: none; padding: 0.45rem 0.95rem; border-radius: 6px; cursor: pointer;">
                        Cancelar
                    </button>
                </div>
            </form>
        </div>
    `;

    syncCardFormEvents();
}

function syncCardFormDraft() {
    const nameEl = document.getElementById('cc-inline-name');
    const currEl = document.getElementById('cc-inline-currency');
    const closeEl = document.getElementById('cc-inline-closing');
    const dueEl = document.getElementById('cc-inline-due');
    const colorEl = document.getElementById('cc-inline-color');

    if (nameEl) cardFormData.name = nameEl.value;
    if (currEl) cardFormData.currency = currEl.value;
    if (closeEl) cardFormData.closing_day = closeEl.value;
    if (dueEl) cardFormData.due_day = dueEl.value;
    if (colorEl) cardFormData.color = colorEl.value;
}

function syncCardFormEvents() {
    const btnPick = document.getElementById('btn-pick-cc-img');
    const inputFile = document.getElementById('cc-inline-img-input');
    const btnCancel = document.getElementById('btn-cancel-cc-inline');
    const form = document.getElementById('cc-inline-form');

    if (btnPick && inputFile) {
        btnPick.onclick = () => {
            syncCardFormDraft();
            inputFile.click();
        };
        inputFile.onchange = async () => {
            const file = inputFile.files && inputFile.files[0];
            if (!file) return;
            syncCardFormDraft();
            pendingCardImageName = file.name;
            pendingCardImageBase64 = await new Promise((resolve, reject) => {
                const reader = new FileReader();
                reader.onload = () => resolve(reader.result);
                reader.onerror = err => reject(err);
                reader.readAsDataURL(file);
            });
            pendingCardPreviewUrl = pendingCardImageBase64;
            renderInlineCardForm();
        };
    }

    if (btnCancel) {
        btnCancel.onclick = () => {
            cardFormMode = null;
            clearPendingCardMedia();
            renderInlineCardForm();
        };
    }

    if (form) {
        form.onsubmit = async (e) => {
            e.preventDefault();
            syncCardFormDraft();

            const name = cardFormData.name.trim();
            const currency = cardFormData.currency;
            const closing_day = parseInt(cardFormData.closing_day, 10) || null;
            const due_day = parseInt(cardFormData.due_day, 10) || null;
            const color = cardFormData.color;

            const isEdit = cardFormMode === 'edit' && cardFormData.id;
            const method = isEdit ? 'PUT' : 'POST';
            const url = isEdit
                ? `http://localhost:3000/api/accounts/${cardFormData.id}`
                : 'http://localhost:3000/api/accounts';

            try {
                const res = await fetch(url, {
                    method,
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        name,
                        type: 'credit_card',
                        balance: 0,
                        currency,
                        closing_day,
                        due_day,
                        color,
                        ...(pendingCardImageBase64 ? {
                            imageBase64: pendingCardImageBase64,
                            imageName: pendingCardImageName
                        } : {})
                    })
                });

                if (!res.ok) throw new Error('Error al guardar la tarjeta');

                cardFormMode = null;
                clearPendingCardMedia();
                renderInlineCardForm();
                await loadCards();
                await loadProjections();
                await loadHistory();
            } catch (err) {
                alert(`Error: ${err.message}`);
            }
        };
    }
}

function sortCardsInMemory() {
    cachedCreditCards.sort((a, b) => {
        const posA = Number.isFinite(Number(a.position)) ? Number(a.position) : 999999;
        const posB = Number.isFinite(Number(b.position)) ? Number(b.position) : 999999;
        if (posA !== posB) return posA - posB;
        return String(a.name || a.title || '').localeCompare(String(b.name || b.title || ''));
    });
}

async function reorderCreditCards(sourceUid, targetUid) {
    if (!sourceUid || !targetUid || sourceUid === targetUid) return;

    const getUid = c => c.id || c.uid;
    const fromIdx = cachedCreditCards.findIndex(c => getUid(c) === sourceUid);
    const toIdx = cachedCreditCards.findIndex(c => getUid(c) === targetUid);
    if (fromIdx === -1 || toIdx === -1) return;

    const reordered = [...cachedCreditCards];
    const [moved] = reordered.splice(fromIdx, 1);
    reordered.splice(toIdx, 0, moved);

    const updates = reordered.map((card, idx) => {
        const newPos = idx + 1;
        card.position = newPos;
        return { uid: getUid(card), position: newPos };
    });

    cachedCreditCards = reordered;
    renderCardsGrid();

    try {
        for (const item of updates) {
            const res = await fetch(`http://localhost:3000/api/accounts/${item.uid}`, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ position: item.position })
            });
            if (!res.ok) throw new Error('No se pudo guardar el nuevo orden');
        }
    } catch (err) {
        alert(`Error al reordenar tarjetas: ${err.message}`);
        await loadCards();
    }
}

function renderCardsGrid() {
    const contentDiv = document.getElementById('cards-content');
    const selectFilter = document.getElementById('filter-history-card');

    if (cachedCreditCards.length === 0) {
        contentDiv.innerHTML = `<p class="loading">No hay tarjetas registradas todavía.</p>`;
        if (selectFilter) selectFilter.innerHTML = `<option value="">Sin tarjetas</option>`;
        return;
    }

    const prevFilterVal = selectFilter ? selectFilter.value : '';
    let filterOptions = '<option value="">Todas las tarjetas</option>';
    cachedCreditCards.forEach(card => {
        const cardId = card.id || card.uid;
        const cardName = card.name || card.title || 'Tarjeta';
        filterOptions += `<option value="${cardId}" ${prevFilterVal === cardId ? 'selected' : ''}>${cardName}</option>`;
    });
    if (selectFilter) {
        selectFilter.innerHTML = filterOptions;
        selectFilter.onchange = () => loadHistory();
    }

    let html = `<div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 0.75rem;">`;
    cachedCreditCards.forEach((card, index) => {
        const cardId = card.id || card.uid;
        const cardName = card.name || card.title || 'Tarjeta sin nombre';
        const closing = card.closing_day || 'N/A';
        const due = card.due_day || 'N/A';
        const cardColor = card.color || '#3b82f6';
        const cardIcon = card.icon || '';
        const cardPosition = card.position !== undefined ? card.position : index + 1;
        const cardCurrency = card.currencyCode || card.currency || 'ARS';

        let iconHtml = `<span style="font-size: 1.2rem; pointer-events: none;">💳</span>`;
        if (cardIcon && cardIcon.startsWith('uploads/')) {
            iconHtml = `<img src="http://localhost:3000/${cardIcon}" draggable="false" style="width: 42px; height: 42px; object-fit: cover; border-radius: 8px; display: block; pointer-events: none;" alt="Logo">`;
        }

        html += `
            <div class="cc-compact-card" data-uid="${cardId}" draggable="true" title="Arrastrá para ordenar" style="
                border-left: 4px solid ${cardColor};
                border: 1px solid var(--border);
                border-left-width: 4px;
                border-left-color: ${cardColor};
                display: flex;
                flex-direction: column;
                justify-content: space-between;
                gap: 0.65rem;
                background: rgba(15, 23, 42, 0.72);
                border-radius: 12px;
                padding: 0.85rem 1rem;
                cursor: grab;
                transition: transform 0.14s ease, opacity 0.14s ease;
            ">
                <div style="display: flex; justify-content: space-between; align-items: center; gap: 0.6rem; pointer-events: none;">
                    <div style="display: flex; align-items: center; gap: 0.65rem; min-width: 0;">
                        <div style="width: 42px; height: 42px; border-radius: 8px; background: rgba(255,255,255,0.05); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                            ${iconHtml}
                        </div>
                        <div style="min-width: 0;">
                            <div style="font-weight: 700; font-size: 0.98rem; color: #f8fafc; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${cardName}</div>
                            <div style="font-size: 0.78rem; color: var(--text-muted); margin-top: 0.1rem;">
                                #${cardPosition} • ${cardCurrency} • Cierre: <strong style="color: #cbd5e1;">${closing}</strong> | Venc.: <strong style="color: #cbd5e1;">${due}</strong>
                            </div>
                        </div>
                    </div>
                    <span style="font-size: 0.78rem; color: var(--text-muted); opacity: 0.7;">⋮⋮</span>
                </div>

                <div style="display: flex; gap: 0.5rem;">
                    <button class="btn-editar-tarjeta" data-id="${cardId}" style="background: rgba(59, 130, 246, 0.2); color: #60a5fa; border: 1px solid rgba(59, 130, 246, 0.4); padding: 0.35rem 0.75rem; border-radius: 6px; cursor: pointer; font-size: 0.78rem; flex: 1;">Editar</button>
                    <button class="btn-eliminar-tarjeta" data-id="${cardId}" style="background: rgba(239, 68, 68, 0.15); color: #f87171; border: 1px solid rgba(239, 68, 68, 0.3); padding: 0.35rem 0.75rem; border-radius: 6px; cursor: pointer; font-size: 0.78rem;">Eliminar</button>
                </div>
            </div>
        `;
    });
    html += `</div>`;
    contentDiv.innerHTML = html;

    document.querySelectorAll('.cc-compact-card').forEach(cardEl => {
        const uid = cardEl.getAttribute('data-uid');

        cardEl.ondragstart = (e) => {
            draggedCardUid = uid;
            cardEl.style.opacity = '0.45';
            if (e.dataTransfer) {
                e.dataTransfer.effectAllowed = 'move';
                e.dataTransfer.setData('text/plain', uid);
            }
        };

        cardEl.ondragend = () => {
            draggedCardUid = null;
            cardEl.style.opacity = '1';
            document.querySelectorAll('.cc-compact-card').forEach(el => {
                el.style.boxShadow = 'none';
            });
        };

        cardEl.ondragover = (e) => {
            if (!draggedCardUid || draggedCardUid === uid) return;
            e.preventDefault();
            if (e.dataTransfer) e.dataTransfer.dropEffect = 'move';
            cardEl.style.boxShadow = '0 0 0 2px #10b981';
        };

        cardEl.ondragleave = () => {
            cardEl.style.boxShadow = 'none';
        };

        cardEl.ondrop = async (e) => {
            e.preventDefault();
            cardEl.style.boxShadow = 'none';
            const sourceUid = draggedCardUid || (e.dataTransfer ? e.dataTransfer.getData('text/plain') : null);
            draggedCardUid = null;
            if (sourceUid && sourceUid !== uid) {
                await reorderCreditCards(sourceUid, uid);
            }
        };
    });

    vincularAccionesTarjetas();
}

async function loadCards() {
    const contentDiv = document.getElementById('cards-content');

    try {
        const res = await fetch('http://localhost:3000/api/credit-cards');
        if (!res.ok) throw new Error('Error al cargar tarjetas');
        cachedCreditCards = await res.json();
        sortCardsInMemory();
        renderCardsGrid();
    } catch (err) {
        console.error('Error cargando tarjetas:', err);
        contentDiv.innerHTML = `<p style="color: #ef4444;">No se pudieron cargar las tarjetas: ${err.message}</p>`;
    }
}

async function loadProjections() {
    const wrapper = document.getElementById('projections-container');
    try {
        const res = await fetch('http://localhost:3000/api/credit-cards/projections');
        if (!res.ok) throw new Error('Error al obtener proyecciones');
        const rows = await res.json();

        if (rows.length === 0) {
            wrapper.innerHTML = `
                <div style="grid-column: 1 / -1; text-align: center; padding: 2rem; background: rgba(15, 23, 42, 0.3); border-radius: var(--radius); border: 1px dashed var(--border);">
                    <span style="font-size: 2rem;">🎉</span>
                    <p style="color: var(--text-muted); font-size: 0.9rem; margin-top: 0.5rem;">No tienes compras en cuotas pendientes en ninguna tarjeta.</p>
                </div>
            `;
            return;
        }

        const groupedByCard = {};
        rows.forEach(row => {
            if (!groupedByCard[row.card_uid]) {
                groupedByCard[row.card_uid] = {
                    cardTitle: row.card_title,
                    currency: row.currency || row.currencyCode || 'ARS',
                    projections: []
                };
            }
            groupedByCard[row.card_uid].projections.push(row);
        });

        let html = '';
        Object.keys(groupedByCard).forEach(cardUid => {
            const cardData = groupedByCard[cardUid];
            const currSymbol = cardData.currency === 'USD' ? 'US$' : '$ ';

            html += `
                <div style="background: rgba(30, 41, 59, 0.4); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.25rem; margin-bottom: 1rem;">
                    <h4 style="margin: 0 0 1rem 0; color: #60a5fa; font-size: 1rem; display: flex; align-items: center; gap: 0.5rem;">
                        💳 ${cardData.cardTitle} (${cardData.currency})
                    </h4>
                    <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 1rem;">
            `;

            cardData.projections.forEach((row, idx) => {
                const rawAmount = Number(row.net_total !== undefined ? row.net_total : (row.total_due || 0));
                const formattedAmount = currSymbol + rawAmount.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
                const isSettled = row.is_settled || rawAmount === 0;
                const isCurrentMonth = idx === 0;

                const badgeBg = isSettled ? 'rgba(16, 185, 129, 0.2)' : (isCurrentMonth ? 'rgba(245, 158, 11, 0.2)' : 'rgba(100, 116, 139, 0.2)');
                const badgeColor = isSettled ? '#34d399' : (isCurrentMonth ? '#fbbf24' : '#94a3b8');
                const badgeText = isSettled ? '✓ LIQUIDADO' : (isCurrentMonth ? '⏳ ACTUAL' : '📅 PROYECTADO');

                html += `
                    <div class="projection-card" data-carduid="${cardUid}" data-cardtitle="${cardData.cardTitle}" data-month="${row.month}" style="background: rgba(15, 23, 42, 0.6); border: 1px solid ${isSettled ? '#10b98140' : (isCurrentMonth ? '#f59e0b40' : 'var(--border)')}; border-radius: 8px; padding: 1rem; display: flex; flex-direction: column; justify-content: space-between; cursor: pointer; transition: all 0.2s ease;">
                        <div>
                            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.5rem;">
                                <span style="font-size: 0.75rem; color: #f8fafc; font-weight: 700;">${row.month}</span>
                                <span style="font-size: 0.65rem; background: ${badgeBg}; color: ${badgeColor}; padding: 0.2rem 0.4rem; border-radius: 4px; font-weight: 700;">
                                    ${badgeText}
                                </span>
                            </div>

                            <div style="font-size: 1.3rem; font-weight: 800; color: ${isSettled ? '#34d399' : 'var(--accent)'}; margin: 0.3rem 0;">
                                ${isSettled ? currSymbol + '0,00' : formattedAmount}
                            </div>

                            <div style="font-size: 0.75rem; color: var(--text-muted); margin-bottom: 0.5rem;">
                                ${row.pending_installments !== undefined ? row.pending_installments : 'Movimiento(s) del'} periodo <span style="font-size: 0.65rem; color: #60a5fa;">(🔍 Ver abajo)</span>
                            </div>
                        </div>

                        ${!isSettled ? `
                            <div style="display: flex; flex-direction: column; gap: 0.35rem; margin-top: 0.5rem;">
                                <button class="btn-liquidar-mes" data-month="${row.month}" data-carduid="${cardUid}" style="background: rgba(16, 185, 129, 0.15); color: #34d399; border: 1px solid rgba(16, 185, 129, 0.4); padding: 0.35rem; border-radius: 6px; cursor: pointer; font-size: 0.7rem; font-weight: 600; width: 100%;">
                                    ✓ Marcar Pagado
                                </button>
                                <button class="btn-pagar-resumen" data-month="${row.month}" data-carduid="${cardUid}" data-cardtitle="${cardData.cardTitle}" data-amount="${rawAmount}" style="background: rgba(59, 130, 246, 0.2); color: #60a5fa; border: 1px solid rgba(59, 130, 246, 0.4); padding: 0.35rem; border-radius: 6px; cursor: pointer; font-size: 0.7rem; font-weight: 600; width: 100%;">
                                    💳 Pagar Resumen (Transferencia)
                                </button>
                            </div>
                        ` : `
                            <div style="text-align: center; font-size: 0.7rem; color: #34d399; background: rgba(16, 185, 129, 0.08); padding: 0.3rem; border-radius: 4px; margin-top: 0.5rem;">
                                Al día
                            </div>
                        `}
                    </div>
                `;
            });

            html += `</div></div>`;
        });

        wrapper.innerHTML = html;
        vincularAccionesProyecciones();
    } catch (err) {
        console.error('Error cargando proyecciones:', err);
        wrapper.innerHTML = `<p style="color: #ef4444; grid-column: 1 / -1;">Error al cargar proyecciones.</p>`;
    }
}

async function loadHistory() {
    const wrapper = document.getElementById('history-container');
    const selectedCardUid = document.getElementById('filter-history-card')?.value || '';

    try {
        const res = await fetch('http://localhost:3000/api/credit-cards/history');
        if (!res.ok) throw new Error('Error al obtener historial');
        let rows = await res.json();

        if (selectedCardUid) {
            rows = rows.filter(r => r.card_uid === selectedCardUid);
        }

        if (rows.length === 0) {
            wrapper.innerHTML = `
                <div style="grid-column: 1 / -1; text-align: center; padding: 1.5rem; background: rgba(15, 23, 42, 0.3); border-radius: var(--radius); border: 1px dashed var(--border);">
                    <p style="color: var(--text-muted); font-size: 0.85rem; margin: 0;">No hay resúmenes pagados registrados en el historial.</p>
                </div>
            `;
            return;
        }

        let html = '';
        rows.forEach(row => {
            const rawAmount = Number(row.total_paid);
            const currSymbol = row.currency === 'USD' ? 'US$' : '$ ';
            const formattedAmount = currSymbol + rawAmount.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

            html += `
                <div class="history-card" data-carduid="${row.card_uid}" data-cardtitle="${row.card_title}" data-month="${row.month}" style="background: rgba(15, 23, 42, 0.6); border: 1px solid #10b98140; border-radius: 8px; padding: 1rem; display: flex; flex-direction: column; justify-content: space-between; cursor: pointer; transition: all 0.2s ease;">
                    <div>
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.5rem;">
                            <span style="font-size: 0.75rem; color: #60a5fa; font-weight: 700;">💳 ${row.card_title}</span>
                            <span style="font-size: 0.65rem; background: rgba(16, 185, 129, 0.2); color: #34d399; padding: 0.2rem 0.4rem; border-radius: 4px; font-weight: 700;">
                                ✓ LIQUIDADO
                            </span>
                        </div>

                        <div style="font-size: 0.85rem; color: #f8fafc; font-weight: bold; margin-bottom: 0.2rem;">
                            Periodo: ${row.month}
                        </div>

                        <div style="font-size: 1.2rem; font-weight: 800; color: #34d399; margin: 0.3rem 0;">
                            ${formattedAmount}
                        </div>

                        <div style="font-size: 0.75rem; color: var(--text-muted);">
                            ${row.paid_installments} cuota(s) pagada(s) <span style="font-size: 0.65rem; color: #60a5fa;">(🔍 Ver auditoría abajo)</span>
                        </div>
                    </div>
                </div>
            `;
        });

        wrapper.innerHTML = html;
        vincularAccionesHistorial();
    } catch (err) {
        console.error('Error cargando historial:', err);
        wrapper.innerHTML = `<p style="color: #ef4444; grid-column: 1 / -1;">Error al cargar historial de resúmenes.</p>`;
    }
}

function vincularAccionesHistorial() {
    document.querySelectorAll('.history-card').forEach(card => {
        card.addEventListener('click', async () => {
            const cardUid = card.dataset.carduid;
            const cardTitle = card.dataset.cardtitle;
            const month = card.dataset.month;

            const detailSection = document.getElementById('summary-detail-section');
            const detailTitle = document.getElementById('detail-section-title');
            const detailContent = document.getElementById('summary-detail-content');

            detailSection.style.display = 'block';
            detailTitle.textContent = `🔍 Auditoría de Historial: ${cardTitle} (${month})`;
            detailContent.innerHTML = `<p style="color: var(--text-muted); text-align: center; margin: 0; padding: 1rem;">Cargando gastos históricos del periodo...</p>`;

            detailSection.scrollIntoView({ behavior: 'smooth' });

            try {
                const res = await fetch(`http://localhost:3000/api/credit-cards/details?card_uid=${cardUid}&month=${month}&status=paid`);
                if (!res.ok) throw new Error('Error al obtener el detalle histórico');
                const installments = await res.json();

                if (installments.length === 0) {
                    detailContent.innerHTML = `<p style="color: var(--text-muted); text-align: center; margin: 0; padding: 1rem;">No hay gastos asociados a este periodo histórico.</p>`;
                    return;
                }

                let htmlTable = `
                    <div style="overflow-x: auto;">
                        <table style="width: 100%; border-collapse: collapse; font-size: 0.85rem; text-align: left;">
                            <thead>
                                <tr style="color: var(--text-muted); border-bottom: 1px solid var(--border);">
                                    <th style="padding: 0.5rem;">Fecha Compra</th>
                                    <th style="padding: 0.5rem;">Detalle / Comercio</th>
                                    <th style="padding: 0.5rem; text-align: center;">Cuota</th>
                                    <th style="padding: 0.5rem; text-align: right;">Monto</th>
                                </tr>
                            </thead>
                            <tbody>
                `;

                installments.forEach(inst => {
                    const amountFormatted = Number(inst.amount).toFixed(2);
                    const purchaseDateFormatted = inst.purchase_date ? inst.purchase_date.split('T')[0] : inst.due_date;

                    const isIncome = inst.item_type === 'INCOME';
                    const amountColor = isIncome ? '#34d399' : '#f8fafc';
                    const amountSign = isIncome ? '-' : '';

                    const catPathParts = [];
                    if (inst.parent_category_title) catPathParts.push(inst.parent_category_title);
                    if (inst.subcategory_title) catPathParts.push(inst.subcategory_title);

                    let categoryDisplay = catPathParts.join(' / ');
                    if (inst.tag_title) {
                        categoryDisplay += categoryDisplay ? ` [${inst.tag_title}]` : `#${inst.tag_title}`;
                    }

                    const commentPart = inst.description ? ` - ${inst.description}` : '';
                    const detailText = categoryDisplay ? `${categoryDisplay}${commentPart}` : (inst.description || (isIncome ? 'Devolución / Ajuste' : 'Compra en cuotas'));

                    const badgeDisplay = isIncome
                        ? `<span style="color: #34d399; font-weight: bold;">🟢 Devolución</span>`
                        : `<span style="color: var(--accent); font-weight: bold;">${inst.installment_number}/${inst.total_installments}</span>`;

                    htmlTable += `
                        <tr style="border-bottom: 1px solid rgba(255,255,255,0.05);">
                            <td style="padding: 0.6rem 0.5rem; color: var(--text-muted);">${purchaseDateFormatted}</td>
                            <td style="padding: 0.6rem 0.5rem; font-weight: 500; color: #f8fafc;">${detailText}</td>
                            <td style="padding: 0.6rem 0.5rem; text-align: center;">${badgeDisplay}</td>
                            <td style="padding: 0.6rem 0.5rem; text-align: right; font-weight: bold; color: ${amountColor};">${amountSign}$${amountFormatted}</td>
                        </tr>
                    `;
                });

                htmlTable += `</tbody></table></div>`;
                detailContent.innerHTML = htmlTable;
            } catch (err) {
                console.error(err);
                detailContent.innerHTML = `<p style="color: #ef4444; text-align: center; margin: 0; padding: 1rem;">Error al cargar el detalle histórico.</p>`;
            }
        });
    });
}

function vincularAccionesProyecciones() {
    document.querySelectorAll('.projection-card').forEach(card => {
        card.addEventListener('click', async (e) => {
            if (e.target.closest('.btn-liquidar-mes') || e.target.closest('.btn-pagar-resumen')) return;

            const cardUid = card.dataset.carduid;
            const cardTitle = card.dataset.cardtitle;
            const month = card.dataset.month;

            const detailSection = document.getElementById('summary-detail-section');
            const detailTitle = document.getElementById('detail-section-title');
            const detailContent = document.getElementById('summary-detail-content');

            detailSection.style.display = 'block';
            detailTitle.textContent = `🔍 Detalle de Resumen: ${cardTitle} (${month})`;
            detailContent.innerHTML = `<p style="color: var(--text-muted); text-align: center; margin: 0; padding: 1rem;">Cargando gastos del periodo...</p>`;

            detailSection.scrollIntoView({ behavior: 'smooth' });

            try {
                const res = await fetch(`http://localhost:3000/api/credit-cards/details?card_uid=${cardUid}&month=${month}&status=pending`);
                if (!res.ok) throw new Error('Error al obtener el detalle de cuotas');
                const installments = await res.json();

                if (installments.length === 0) {
                    detailContent.innerHTML = `<p style="color: var(--text-muted); text-align: center; margin: 0; padding: 1rem;">No hay gastos pendientes registrados en este periodo.</p>`;
                    return;
                }

                const devoluciones = installments.filter(inst =>
                    inst.item_type === 'INCOME' ||
                    inst.type === 'INCOME' ||
                    Number(inst.amount) < 0
                );

                const consumos = installments.filter(inst =>
                    (inst.item_type === 'EXPENSE' || inst.type === 'EXPENSE' || !inst.item_type) &&
                    Number(inst.amount) >= 0
                );

                const totalDevoluciones = devoluciones.reduce((acc, inst) => acc + Number(inst.amount), 0);
                const totalConsumos = consumos.reduce((acc, inst) => acc + Number(inst.amount), 0);
                const totalRealAPagar = totalConsumos - totalDevoluciones;

                let htmlTable = `<div style="display: flex; flex-direction: column; gap: 1.5rem;">`;

                if (devoluciones.length > 0) {
                    htmlTable += `
                        <div>
                            <h4 style="margin: 0 0 0.5rem 0; font-size: 0.85rem; color: #34d399; text-transform: uppercase; letter-spacing: 0.05em;">
                                💳 Consolidado / Créditos a Favor (Ajustes)
                            </h4>
                            <table style="width: 100%; border-collapse: collapse; font-size: 0.85rem; text-align: left;">
                                <thead>
                                    <tr style="color: var(--text-muted); border-bottom: 1px solid var(--border);">
                                        <th style="padding: 0.4rem;">Fecha</th>
                                        <th style="padding: 0.4rem;">Concepto</th>
                                        <th style="padding: 0.4rem; text-align: right;">Pesos</th>
                                    </tr>
                                </thead>
                                <tbody>
                    `;
                    devoluciones.forEach(inst => {
                        const dateStr = inst.purchase_date ? inst.purchase_date.split('T')[0] : inst.due_date;
                        const desc = inst.description || 'Devolución / Ajuste a favor';
                        htmlTable += `
                            <tr style="border-bottom: 1px solid rgba(255,255,255,0.05);">
                                <td style="padding: 0.5rem 0.4rem; color: var(--text-muted);">${dateStr}</td>
                                <td style="padding: 0.5rem 0.4rem; color: #f8fafc;">${desc}</td>
                                <td style="padding: 0.5rem 0.4rem; text-align: right; color: #34d399; font-weight: bold;">-$${Number(inst.amount).toFixed(2)}</td>
                            </tr>
                        `;
                    });
                    htmlTable += `
                                <tr style="border-top: 1px solid var(--border); font-weight: bold;">
                                    <td colspan="2" style="padding: 0.5rem 0.4rem; text-align: right; color: var(--text-muted);">Subtotal Créditos:</td>
                                    <td style="padding: 0.5rem 0.4rem; text-align: right; color: #34d399;">-$${totalDevoluciones.toFixed(2)}</td>
                                </tr>
                            </tbody>
                        </table>
                    </div>`;
                }

                htmlTable += `
                    <div>
                        <h4 style="margin: 0 0 0.5rem 0; font-size: 0.85rem; color: #60a5fa; text-transform: uppercase; letter-spacing: 0.05em;">
                            🛒 Detalle del Consumo
                        </h4>
                        <table style="width: 100%; border-collapse: collapse; font-size: 0.85rem; text-align: left;">
                            <thead>
                                <tr style="color: var(--text-muted); border-bottom: 1px solid var(--border);">
                                    <th style="padding: 0.4rem;">Fecha</th>
                                    <th style="padding: 0.4rem;">Referencia / Comercio</th>
                                    <th style="padding: 0.4rem; text-align: center;">Cuota</th>
                                    <th style="padding: 0.4rem; text-align: right;">Pesos</th>
                                </tr>
                            </thead>
                            <tbody>
                `;

                consumos.forEach(inst => {
                    const dateStr = inst.purchase_date ? inst.purchase_date.split('T')[0] : inst.due_date;

                    let catPath = '';
                    if (inst.parent_category_title && inst.subcategory_title) {
                        catPath = `${inst.parent_category_title} / ${inst.subcategory_title}`;
                    } else if (inst.subcategory_title || inst.parent_category_title) {
                        catPath = inst.subcategory_title || inst.parent_category_title;
                    }
                    const tagPart = inst.tag_title ? ` [#${inst.tag_title}]` : '';
                    const commentPart = inst.description ? ` (${inst.description})` : '';
                    const detailText = catPath ? `${catPath}${tagPart}${commentPart}` : (inst.description || 'Gasto en cuotas');

                    htmlTable += `
                        <tr style="border-bottom: 1px solid rgba(255,255,255,0.05);">
                            <td style="padding: 0.5rem 0.4rem; color: var(--text-muted);">${dateStr}</td>
                            <td style="padding: 0.5rem 0.4rem; color: #f8fafc;">${detailText}</td>
                            <td style="padding: 0.5rem 0.4rem; text-align: center; color: var(--accent); font-weight: bold;">${inst.installment_number}/${inst.total_installments}</td>
                            <td style="padding: 0.5rem 0.4rem; text-align: right; font-weight: bold; color: #f8fafc;">$${Number(inst.amount).toFixed(2)}</td>
                        </tr>
                    `;
                });

                htmlTable += `
                            <tr style="border-top: 1px solid var(--border); font-weight: bold;">
                                <td colspan="3" style="padding: 0.5rem 0.4rem; text-align: right; color: var(--text-muted);">Total Consumos:</td>
                                <td style="padding: 0.5rem 0.4rem; text-align: right; color: #f8fafc;">$${totalConsumos.toFixed(2)}</td>
                            </tr>
                        </tbody>
                    </table>
                </div>`;

                htmlTable += `
                    <div style="background: rgba(30, 41, 59, 0.8); padding: 1rem; border-radius: 8px; border: 1px solid var(--border); display: flex; justify-content: space-between; align-items: center; margin-top: 0.5rem;">
                        <span style="font-size: 1.1rem; font-weight: bold; color: #f8fafc;">🏷️ TOTAL A PAGAR</span>
                        <span style="font-size: 1.4rem; font-weight: 800; color: #3b82f6;">$ ${totalRealAPagar.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}</span>
                    </div>
                </div>`;

                detailContent.innerHTML = htmlTable;
            } catch (err) {
                console.error(err);
                detailContent.innerHTML = `<p style="color: #ef4444; text-align: center; margin: 0; padding: 1rem;">Error al cargar el detalle del resumen.</p>`;
            }
        });
    });

    const btnCloseDetail = document.getElementById('btn-close-detail');
    if (btnCloseDetail) {
        btnCloseDetail.onclick = () => {
            document.getElementById('summary-detail-section').style.display = 'none';
        };
    }

    document.querySelectorAll('.btn-liquidar-mes').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const month = e.target.dataset.month;
            const cardUid = e.target.dataset.carduid;

            if (confirm(`¿Deseas marcar las cuotas del periodo ${month} como pagadas para esta tarjeta?`)) {
                try {
                    const res = await fetch('http://localhost:3000/api/credit-cards/settle', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ month, card_uid: cardUid })
                    });

                    if (!res.ok) throw new Error('Error al registrar la liquidación');

                    await loadProjections();
                    await loadHistory();
                } catch (err) {
                    alert(`Error: ${err.message}`);
                }
            }
        });
    });

    document.querySelectorAll('.btn-pagar-resumen').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const month = e.target.dataset.month;
            const cardUid = e.target.dataset.carduid;
            const cardTitle = e.target.dataset.cardtitle;
            const amount = e.target.dataset.amount;

            abrirModalPago(cardUid, cardTitle, month, amount);
        });
    });
}

async function abrirModalPago(cardUid, cardTitle, month, amount) {
    const modal = document.getElementById('payment-modal');
    document.getElementById('pay-card-uid').value = cardUid;
    document.getElementById('pay-month').value = month;
    document.getElementById('pay-month-display').value = `${cardTitle} - Periodo: ${month}`;
    document.getElementById('pay-amount-raw').value = amount;

    const today = new Date().toISOString().split('T')[0];
    document.getElementById('pay-date').value = today;

    const formattedAmount = Number(amount).toFixed(2);
    document.getElementById('pay-amount-display').value = `$${formattedAmount}`;

    const selectAccount = document.getElementById('pay-from-account');
    selectAccount.innerHTML = `<option value="">Cargando cuentas...</option>`;

    try {
        const res = await fetch('http://localhost:3000/api/accounts');
        const accounts = await res.json();
        const validAccounts = accounts.filter(acc => acc.uid !== cardUid);

        if (validAccounts.length === 0) {
            selectAccount.innerHTML = `<option value="">No hay cuentas disponibles</option>`;
            return;
        }

        const accountSelect = document.getElementById('pay-from-account');
        let options = '<option value="">-- Seleccionar Cuenta de Pago --</option>';

        const validPayAccounts = accounts.filter(acc => !acc.type || acc.type !== 'credit_card');

        validPayAccounts.forEach(acc => {
            options += `<option value="${acc.uid}">${acc.title} (${acc.currencyCode || 'ARS'})</option>`;
        });

        accountSelect.innerHTML = options;

        modal.style.display = 'flex';
    } catch (err) {
        console.error('Error cargando cuentas para pago:', err);
        alert('No se pudieron cargar las cuentas');
    }
}

function configurarModalPago() {
    const modal = document.getElementById('payment-modal');
    const btnCancel = document.getElementById('btn-cancel-pay');
    const form = document.getElementById('payment-form');

    btnCancel.onclick = () => {
        modal.style.display = 'none';
    };

    form.onsubmit = async (e) => {
        e.preventDefault();
        const cardUid = document.getElementById('pay-card-uid').value;
        const month = document.getElementById('pay-month').value;
        const amount = parseFloat(document.getElementById('pay-amount-raw').value);
        const fromAccountUid = document.getElementById('pay-from-account').value;
        const paymentDate = document.getElementById('pay-date').value;

        if (!fromAccountUid || isNaN(amount) || !paymentDate) {
            alert('Completa la cuenta de origen y la fecha de pago.');
            return;
        }

        try {
            const transferRes = await fetch('http://localhost:3000/api/transfers', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    fromAccountUid,
                    toAccountUid: cardUid,
                    fromAmount: amount,
                    toAmount: amount,
                    comment: `Pago de resumen ${month}`,
                    date: paymentDate
                })
            });

            if (!transferRes.ok) throw new Error('Error al registrar la transferencia de pago');

            const settleRes = await fetch('http://localhost:3000/api/credit-cards/settle', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ month, card_uid: cardUid })
            });

            if (!settleRes.ok) throw new Error('Error al liquidar las cuotas del periodo');

            modal.style.display = 'none';
            alert('¡Resumen pagado y liquidado con éxito!');
            await loadProjections();
            await loadHistory();
            document.getElementById('summary-detail-section').style.display = 'none';
        } catch (err) {
            alert(`Error al procesar el pago: ${err.message}`);
        }
    };
}

function configurarEventosTarjetas() {
    const btnNueva = document.getElementById('btn-nueva-tarjeta');

    if (btnNueva) {
        btnNueva.onclick = () => {
            clearPendingCardMedia();
            cardFormMode = 'create';
            cardFormData = {
                id: '',
                name: '',
                currency: 'ARS',
                closing_day: '',
                due_day: '',
                color: '#3b82f6',
                existingIcon: ''
            };
            renderInlineCardForm();
        };
    }
}

function vincularAccionesTarjetas() {
    document.querySelectorAll('.btn-editar-tarjeta').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.dataset.id;
            const card = cachedCreditCards.find(c => String(c.id || c.uid) === String(id)) || {};

            clearPendingCardMedia();
            cardFormMode = 'edit';
            cardFormData = {
                id,
                name: card.name || card.title || '',
                currency: card.currencyCode || card.currency || 'ARS',
                closing_day: card.closing_day || '',
                due_day: card.due_day || '',
                color: card.color || '#3b82f6',
                existingIcon: card.icon || ''
            };
            renderInlineCardForm();
            window.scrollTo({ top: 0, behavior: 'smooth' });
        });
    });

    document.querySelectorAll('.btn-eliminar-tarjeta').forEach(btn => {
        btn.addEventListener('click', async () => {
            const cardId = btn.dataset.id;

            if (!confirm('¿Estás seguro de que deseas eliminar esta tarjeta?')) {
                return;
            }

            try {
                const res = await fetch(`http://localhost:3000/api/accounts/${cardId}`, {
                    method: 'DELETE'
                });

                if (!res.ok) {
                    const errData = await res.json();
                    throw new Error(errData.error || 'Error al eliminar la tarjeta');
                }

                if (cardFormData.id === cardId) {
                    cardFormMode = null;
                    clearPendingCardMedia();
                    renderInlineCardForm();
                }

                await loadCards();
                await loadProjections();
                await loadHistory();
            } catch (err) {
                alert(`No se pudo eliminar: ${err.message}`);
            }
        });
    });
}