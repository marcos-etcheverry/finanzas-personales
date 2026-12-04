export async function render() {
    const container = document.getElementById('app-view');

    container.innerHTML = `
        <div class="view-card" style="display: flex; flex-direction: column; gap: 1rem; padding: 1.15rem 1.35rem;">
            <!-- CABECERA UNIFICADA -->
            <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.75rem; padding-bottom: 0.75rem; border-bottom: 1px solid var(--border);">
                <div style="display: flex; align-items: center; gap: 0.7rem; flex-wrap: wrap;">
                    <h2 id="form-mode-title" style="margin: 0; font-size: 1.2rem; font-weight: 800; letter-spacing: -0.01em;">Movimientos</h2>
                    <span id="form-currency-badge" style="font-size: 0.74rem; font-weight: 700; padding: 0.2rem 0.6rem; border-radius: 999px; background: rgba(59, 130, 246, 0.14); color: #60a5fa; border: 1px solid rgba(59, 130, 246, 0.3);">ARS · $</span>
                </div>

                <button id="btn-toggle-form" type="button" style="background: rgba(59, 130, 246, 0.16); color: #93c5fd; border: 1px solid rgba(59, 130, 246, 0.35); padding: 0.42rem 0.85rem; border-radius: 9px; cursor: pointer; font-weight: 700; font-size: 0.8rem; transition: all 0.16s;">
                    ✕ Ocultar
                </button>
            </div>

            <!-- FORMULARIO UNIFICADO COLAPSIBLE -->
            <div id="form-collapsible-container" style="display: block;">
                <!-- Selector de Tipo (Pills compactos) -->
                <div style="display: grid; grid-template-columns: repeat(3, 1fr); gap: 0.45rem; margin-bottom: 0.95rem; background: rgba(9, 13, 22, 0.75); padding: 0.28rem; border-radius: 11px; border: 1px solid var(--border);">
                    <button type="button" class="mov-tab active" data-type="EXPENSE" style="padding: 0.45rem 0.65rem; border-radius: 8px; border: 1px solid rgba(239, 68, 68, 0.55); background: rgba(239, 68, 68, 0.18); color: #f87171; font-weight: 700; font-size: 0.82rem; cursor: pointer; transition: all 0.16s;">
                        Gasto
                    </button>
                    <button type="button" class="mov-tab" data-type="INCOME" style="padding: 0.45rem 0.65rem; border-radius: 8px; border: 1px solid transparent; background: transparent; color: var(--text-muted); font-weight: 700; font-size: 0.82rem; cursor: pointer; transition: all 0.16s;">
                        Ingreso
                    </button>
                    <button type="button" class="mov-tab" data-type="TRANSFER" style="padding: 0.45rem 0.65rem; border-radius: 8px; border: 1px solid transparent; background: transparent; color: var(--text-muted); font-weight: 700; font-size: 0.82rem; cursor: pointer; transition: all 0.16s;">
                        Transferencia
                    </button>
                </div>

                <form id="movement-form" style="display: flex; flex-direction: column; gap: 0.95rem;">
                    <input type="hidden" id="edit-uid" value="">
                    <input type="hidden" id="edit-kind" value="">
                    <input type="hidden" id="mov-current-type" value="EXPENSE">

                    <!-- SECCIÓN GASTO / INGRESO -->
                    <div id="section-standard" style="display: flex; flex-direction: column; gap: 0.95rem;">
                        <!-- Fila alineada: Ícono Categoría + Símbolo + Monto + Combo Cuenta + Fecha -->
                        <div style="display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; background: rgba(9, 13, 22, 0.65); border: 1px solid var(--border); border-radius: 13px; padding: 0.75rem 0.95rem;">
                            <div id="selected-category-badge" style="width: 52px; height: 52px; border-radius: 13px; background: rgba(30, 41, 59, 0.9); border: 1.5px solid rgba(59, 130, 246, 0.55); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                                <span style="font-size: 1.5rem;">📁</span>
                            </div>

                            <div style="display: flex; align-items: baseline; gap: 0.4rem; flex: 1; min-width: 130px;">
                                <span id="std-currency-symbol" style="font-size: 1.65rem; font-weight: 800; color: #94a3b8; user-select: none;">$</span>
                                <input type="number" step="0.01" id="mov-amount" placeholder="0.00" style="width: 100%; min-width: 90px; background: transparent; border: none; outline: none; color: var(--text); font-size: 1.75rem; font-weight: 800; letter-spacing: -0.02em; padding: 0;">
                            </div>

                            <input type="hidden" id="mov-account" value="">
                            <div id="account-combo-wrapper" class="account-combo-root" data-target-input="mov-account" data-combo-key="std" style="position: relative; flex: 0 1 250px; min-width: 210px;">
                                <button type="button" id="account-combo-trigger" class="account-combo-trigger" style="width: 100%; padding: 0.5rem 0.7rem; border-radius: 11px; border: 1px solid var(--border); background: rgba(15, 23, 42, 0.85); color: var(--text); cursor: pointer; display: flex; align-items: center; justify-content: space-between; gap: 0.55rem; text-align: left; box-sizing: border-box;">
                                    <div id="account-combo-selected" class="account-combo-selected" style="display: flex; align-items: center; gap: 0.55rem; min-width: 0; flex: 1;">
                                        <span style="color: var(--text-muted); font-size: 0.82rem;">Cargando cuentas...</span>
                                    </div>
                                    <span style="color: var(--text-muted); font-size: 0.76rem; flex-shrink: 0;">▾</span>
                                </button>
                                <div id="account-combo-menu" class="account-combo-menu" style="display: none; position: absolute; top: calc(100% + 6px); left: 0; right: 0; z-index: 40; background: #0f172a; border: 1px solid var(--border); border-radius: 12px; padding: 0.35rem; max-height: 260px; overflow-y: auto; box-shadow: 0 14px 32px rgba(0, 0, 0, 0.55);"></div>
                            </div>

                            <div style="background: rgba(15, 23, 42, 0.85); border: 1px solid var(--border); border-radius: 11px; padding: 0.38rem 0.6rem; display: flex; flex-direction: column; justify-content: center; flex-shrink: 0;">
                                <label for="mov-date" style="display: block; font-size: 0.64rem; color: var(--text-muted); margin-bottom: 0.08rem; text-transform: uppercase; letter-spacing: 0.04em;">Fecha</label>
                                <input type="date" id="mov-date" style="background: transparent; border: none; outline: none; color: var(--text); font-size: 0.82rem; padding: 0;">
                            </div>
                        </div>

                        <!-- Cuotas (solo gasto con tarjeta de crédito) -->
                        <div id="installments-container" style="display: none; background: rgba(59, 130, 246, 0.08); border: 1px solid rgba(59, 130, 246, 0.28); border-radius: 12px; padding: 0.75rem 0.95rem;">
                            <label for="mov-installments" style="display: block; font-size: 0.78rem; font-weight: 700; color: #60a5fa; margin-bottom: 0.3rem;">Cuotas (Tarjeta de crédito)</label>
                            <select id="mov-installments" style="width: 100%; padding: 0.5rem 0.65rem; border-radius: 8px; border: 1px solid var(--border); background: rgba(9, 13, 22, 0.9); color: var(--text); font-size: 0.85rem;">
                                <option value="1">1 pago</option>
                                <option value="2">2 cuotas</option>
                                <option value="3">3 cuotas</option>
                                <option value="6">6 cuotas</option>
                                <option value="12">12 cuotas</option>
                            </select>
                        </div>

                        <!-- Categorías principales con imágenes grandes -->
                        <div style="display: flex; flex-direction: column; gap: 0.45rem; background: rgba(9, 13, 22, 0.55); padding: 0.85rem 0.95rem; border-radius: 13px; border: 1px solid var(--border);">
                            <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem;">
                                <label style="font-size: 0.8rem; font-weight: 700; color: var(--text-muted);">Categoría</label>
                                <div id="selected-subcategory-pill" style="display: none; align-items: center; gap: 0.4rem; font-size: 0.74rem; color: #34d399; background: rgba(16, 185, 129, 0.14); border: 1px solid rgba(16, 185, 129, 0.35); padding: 0.15rem 0.55rem; border-radius: 999px;"></div>
                            </div>
                            <input type="hidden" id="mov-selected-category" value="">
                            <input type="hidden" id="mov-selected-subcategory" value="">
                            <div id="category-carousel" style="display: flex; gap: 0.65rem; overflow-x: auto; padding: 0.2rem 0 0.35rem;">
                                <span style="font-size: 0.8rem; color: var(--text-muted);">Cargando...</span>
                            </div>
                        </div>

                        <!-- Etiqueta -->
                        <div>
                            <label for="mov-tag" style="display: block; font-size: 0.78rem; font-weight: 600; color: var(--text-muted); margin-bottom: 0.3rem;">Etiqueta</label>
                            <input type="text" id="mov-tag" placeholder="ej. supermercado, viaje" style="width: 100%; padding: 0.55rem 0.7rem; border-radius: 10px; border: 1px solid var(--border); background: rgba(9, 13, 22, 0.75); color: var(--text); font-size: 0.86rem;">
                        </div>
                    </div>

                    <!-- SECCIÓN TRANSFERENCIA -->
                    <div id="section-transfer" style="display: none; flex-direction: column; gap: 0.95rem;">
                        <!-- Fila alineada: Símbolo + Monto Origen + Fecha -->
                        <div style="display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; background: rgba(9, 13, 22, 0.65); border: 1px solid var(--border); border-radius: 13px; padding: 0.75rem 0.95rem;">
                            <div style="display: flex; flex-direction: column; gap: 0.15rem; flex: 1; min-width: 150px;">
                                <span id="tr-from-label" style="font-size: 0.68rem; font-weight: 700; color: var(--text-muted); text-transform: uppercase; letter-spacing: 0.04em;">Sale de origen</span>
                                <div style="display: flex; align-items: baseline; gap: 0.4rem;">
                                    <span id="tr-currency-symbol" style="font-size: 1.65rem; font-weight: 800; color: #94a3b8; user-select: none;">$</span>
                                    <input type="number" step="0.01" id="tr-from-amount" placeholder="0.00" style="width: 100%; min-width: 90px; background: transparent; border: none; outline: none; color: var(--text); font-size: 1.75rem; font-weight: 800; letter-spacing: -0.02em; padding: 0;">
                                </div>
                            </div>

                            <div style="background: rgba(15, 23, 42, 0.85); border: 1px solid var(--border); border-radius: 11px; padding: 0.38rem 0.6rem; display: flex; flex-direction: column; justify-content: center; flex-shrink: 0;">
                                <label for="tr-date" style="display: block; font-size: 0.64rem; color: var(--text-muted); margin-bottom: 0.08rem; text-transform: uppercase; letter-spacing: 0.04em;">Fecha</label>
                                <input type="date" id="tr-date" style="background: transparent; border: none; outline: none; color: var(--text); font-size: 0.82rem; padding: 0;">
                            </div>
                        </div>

                        <!-- Cuentas Origen / Destino con mismo layout visual -->
                        <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.85rem;">
                            <div style="background: rgba(9, 13, 22, 0.55); border: 1px solid var(--border); border-radius: 12px; padding: 0.75rem 0.9rem;">
                                <label style="display: block; font-size: 0.75rem; font-weight: 700; color: var(--text-muted); margin-bottom: 0.45rem;">Cuenta Origen</label>
                                <input type="hidden" id="tr-from-account" value="">
                                <div id="tr-from-combo-wrapper" class="account-combo-root" data-target-input="tr-from-account" data-combo-key="trFrom" style="position: relative; width: 100%;">
                                    <button type="button" id="tr-from-combo-trigger" class="account-combo-trigger" style="width: 100%; padding: 0.5rem 0.7rem; border-radius: 11px; border: 1px solid var(--border); background: rgba(15, 23, 42, 0.85); color: var(--text); cursor: pointer; display: flex; align-items: center; justify-content: space-between; gap: 0.55rem; text-align: left; box-sizing: border-box;">
                                        <div id="tr-from-combo-selected" class="account-combo-selected" style="display: flex; align-items: center; gap: 0.55rem; min-width: 0; flex: 1;">
                                            <span style="color: var(--text-muted); font-size: 0.82rem;">Cargando cuentas...</span>
                                        </div>
                                        <span style="color: var(--text-muted); font-size: 0.76rem; flex-shrink: 0;">▾</span>
                                    </button>
                                    <div id="tr-from-combo-menu" class="account-combo-menu" style="display: none; position: absolute; top: calc(100% + 6px); left: 0; right: 0; z-index: 40; background: #0f172a; border: 1px solid var(--border); border-radius: 12px; padding: 0.35rem; max-height: 260px; overflow-y: auto; box-shadow: 0 14px 32px rgba(0, 0, 0, 0.55);"></div>
                                </div>
                            </div>

                            <div style="background: rgba(9, 13, 22, 0.55); border: 1px solid var(--border); border-radius: 12px; padding: 0.75rem 0.9rem;">
                                <label style="display: block; font-size: 0.75rem; font-weight: 700; color: var(--text-muted); margin-bottom: 0.45rem;">Cuenta Destino</label>
                                <input type="hidden" id="tr-to-account" value="">
                                <div id="tr-to-combo-wrapper" class="account-combo-root" data-target-input="tr-to-account" data-combo-key="trTo" style="position: relative; width: 100%;">
                                    <button type="button" id="tr-to-combo-trigger" class="account-combo-trigger" style="width: 100%; padding: 0.5rem 0.7rem; border-radius: 11px; border: 1px solid var(--border); background: rgba(15, 23, 42, 0.85); color: var(--text); cursor: pointer; display: flex; align-items: center; justify-content: space-between; gap: 0.55rem; text-align: left; box-sizing: border-box;">
                                        <div id="tr-to-combo-selected" class="account-combo-selected" style="display: flex; align-items: center; gap: 0.55rem; min-width: 0; flex: 1;">
                                            <span style="color: var(--text-muted); font-size: 0.82rem;">Cargando cuentas...</span>
                                        </div>
                                        <span style="color: var(--text-muted); font-size: 0.76rem; flex-shrink: 0;">▾</span>
                                    </button>
                                    <div id="tr-to-combo-menu" class="account-combo-menu" style="display: none; position: absolute; top: calc(100% + 6px); left: 0; right: 0; z-index: 40; background: #0f172a; border: 1px solid var(--border); border-radius: 12px; padding: 0.35rem; max-height: 260px; overflow-y: auto; box-shadow: 0 14px 32px rgba(0, 0, 0, 0.55);"></div>
                                </div>
                            </div>
                        </div>

                        <!-- Bloque Multimoneda (visible solo cuando moneda origen != moneda destino) -->
                        <div id="tr-fx-panel" style="display: none; flex-direction: column; gap: 0.75rem; background: rgba(59, 130, 246, 0.08); border: 1px solid rgba(59, 130, 246, 0.32); border-radius: 13px; padding: 0.85rem 0.95rem;">
                            <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem;">
                                <span style="font-size: 0.78rem; font-weight: 700; color: #93c5fd;">Conversión entre monedas</span>
                                <span id="tr-implied-rate-pill" style="font-size: 0.74rem; font-weight: 700; color: #34d399; background: rgba(16, 185, 129, 0.14); border: 1px solid rgba(16, 185, 129, 0.32); padding: 0.16rem 0.55rem; border-radius: 999px;">TC implícito: —</span>
                            </div>

                            <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 0.75rem; align-items: end;">
                                <div>
                                    <label for="tr-to-amount" id="tr-to-amount-label" style="display: block; font-size: 0.74rem; font-weight: 700; color: var(--text-muted); margin-bottom: 0.3rem;">Monto Destino</label>
                                    <div style="display: flex; align-items: center; gap: 0.45rem; background: rgba(9, 13, 22, 0.85); border: 1px solid var(--border); border-radius: 10px; padding: 0.48rem 0.7rem;">
                                        <span id="tr-to-currency-symbol" style="font-size: 1.05rem; font-weight: 800; color: #34d399;">U$S</span>
                                        <input type="number" step="0.01" id="tr-to-amount" placeholder="0.00" style="width: 100%; background: transparent; border: none; outline: none; color: var(--text); font-size: 1.05rem; font-weight: 800; padding: 0;">
                                    </div>
                                </div>

                                <div>
                                    <label for="tr-fx-rate" id="tr-fx-rate-label" style="display: block; font-size: 0.74rem; font-weight: 700; color: var(--text-muted); margin-bottom: 0.3rem;">Tipo de cambio (ARS por 1 USD)</label>
                                    <div style="display: flex; align-items: center; gap: 0.45rem; background: rgba(9, 13, 22, 0.85); border: 1px solid var(--border); border-radius: 10px; padding: 0.48rem 0.7rem;">
                                        <input type="number" step="0.01" id="tr-fx-rate" placeholder="ej. 1250.00" style="width: 100%; background: transparent; border: none; outline: none; color: var(--text); font-size: 0.98rem; font-weight: 700; padding: 0;">
                                    </div>
                                </div>

                                <div style="display: flex; gap: 0.4rem;">
                                    <button type="button" id="btn-calc-to-from-rate" style="flex: 1; background: rgba(59, 130, 246, 0.2); color: #93c5fd; border: 1px solid rgba(59, 130, 246, 0.4); padding: 0.52rem 0.65rem; border-radius: 10px; cursor: pointer; font-size: 0.76rem; font-weight: 700; white-space: nowrap;">
                                        Calcular destino
                                    </button>
                                    <button type="button" id="btn-calc-from-rate" style="flex: 1; background: rgba(148, 163, 184, 0.14); color: var(--text); border: 1px solid var(--border); padding: 0.52rem 0.65rem; border-radius: 10px; cursor: pointer; font-size: 0.76rem; font-weight: 700; white-space: nowrap;">
                                        Calcular origen
                                    </button>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Comentario común -->
                    <div>
                        <label for="mov-comment" style="display: block; font-size: 0.78rem; font-weight: 600; color: var(--text-muted); margin-bottom: 0.3rem;">Comentario</label>
                        <textarea id="mov-comment" rows="2" placeholder="Agregá una nota o detalle..." style="width: 100%; padding: 0.55rem 0.7rem; border-radius: 10px; border: 1px solid var(--border); background: rgba(9, 13, 22, 0.75); color: var(--text); font-size: 0.86rem; resize: vertical;"></textarea>
                    </div>

                    <!-- Acciones -->
                    <div style="display: flex; gap: 0.65rem; flex-wrap: wrap; padding-top: 0.15rem;">
                        <button type="submit" id="btn-submit-mov" style="flex: 2; min-width: 180px; background: linear-gradient(135deg, #3b82f6 0%, #2563eb 100%); color: white; border: none; padding: 0.72rem 1.15rem; border-radius: 11px; cursor: pointer; font-weight: 700; font-size: 0.88rem;">
                            Registrar Movimiento
                        </button>
                        <button type="button" id="btn-cancel-edit" style="flex: 1; min-width: 110px; background: rgba(100, 116, 139, 0.25); color: var(--text); border: 1px solid var(--border); padding: 0.72rem 0.95rem; border-radius: 11px; cursor: pointer; font-weight: 600; display: none;">
                            Cancelar
                        </button>
                    </div>
                </form>
            </div>

            <!-- MODAL DE SUBCATEGORÍAS -->
            <div id="subcategory-modal-backdrop" style="display: none; position: fixed; inset: 0; z-index: 80; background: rgba(2, 6, 23, 0.78); backdrop-filter: blur(4px); align-items: center; justify-content: center; padding: 1rem;">
                <div id="subcategory-modal-card" style="width: 100%; max-width: 540px; background: #0f172a; border: 1px solid var(--border); border-radius: 18px; padding: 1.35rem; box-shadow: 0 24px 60px rgba(0, 0, 0, 0.65); display: flex; flex-direction: column; gap: 1.1rem; max-height: 85vh; overflow-y: auto;">
                    <div style="display: flex; justify-content: space-between; align-items: center; gap: 1rem;">
                        <div id="subcategory-modal-header" style="display: flex; align-items: center; gap: 0.75rem; min-width: 0;"></div>
                        <button type="button" id="btn-close-submodal" style="background: rgba(255,255,255,0.06); color: var(--text); border: 1px solid var(--border); width: 34px; height: 34px; border-radius: 10px; cursor: pointer; font-size: 1rem; flex-shrink: 0;">✕</button>
                    </div>

                    <div id="subcategory-modal-grid" style="display: grid; grid-template-columns: repeat(auto-fill, minmax(116px, 1fr)); gap: 0.75rem;"></div>

                    <div style="display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; padding-top: 0.35rem; border-top: 1px solid var(--border);">
                        <button type="button" id="btn-clear-subcat" style="background: transparent; color: var(--text-muted); border: 1px solid var(--border); padding: 0.55rem 0.9rem; border-radius: 10px; cursor: pointer; font-size: 0.82rem; font-weight: 600;">
                            Solo categoría principal
                        </button>
                        <button type="button" id="btn-done-subcat" style="background: linear-gradient(135deg, #10b981 0%, #059669 100%); color: white; border: none; padding: 0.55rem 1.1rem; border-radius: 10px; cursor: pointer; font-size: 0.84rem; font-weight: 700;">
                            Listo
                        </button>
                    </div>
                </div>
            </div>

            <!-- HISTORIAL RECIENTE -->
            <div style="display: flex; flex-direction: column; gap: 0.65rem; padding-top: 0.25rem; border-top: 1px solid var(--border);">
                <h3 style="margin: 0; font-size: 1rem;">Últimos Movimientos Registrados</h3>
                <div id="recent-movements" class="loading">Cargando historial...</div>
            </div>
        </div>
    `;

    await initializeMovementView();
}

let cachedAccounts = [];
let cachedCategories = [];
let cachedTransactions = [];
let cachedTransfers = [];
let openAccountComboKey = null;
let activeSubModalParentUid = null;

function getCurrencyInfo(currencyRaw) {
    const code = String(currencyRaw || 'ARS').trim().toUpperCase();
    if (code.includes('USD') || code.includes('US$') || code.includes('DOL')) {
        return { code: 'USD', symbol: 'U$S' };
    }
    if (code.includes('EUR') || code.includes('€')) {
        return { code: 'EUR', symbol: '€' };
    }
    return { code: 'ARS', symbol: '$' };
}

function renderAccountIconHtml(acc, sizePx = 32) {
    if (acc?.icon && String(acc.icon).startsWith('uploads/')) {
        return `<img src="http://localhost:3000/${acc.icon}" style="width: ${sizePx}px; height: ${sizePx}px; object-fit: cover; border-radius: 8px; display: block;" alt="${acc.title || 'Cuenta'}">`;
    }
    if (acc?.icon) {
        return `<span style="font-size: ${Math.max(14, Math.round(sizePx * 0.55))}px; line-height: 1;">${acc.icon}</span>`;
    }
    return `<span style="font-size: ${Math.max(14, Math.round(sizePx * 0.55))}px; line-height: 1;">💳</span>`;
}

function renderCategoryIconHtml(cat, sizePx = 68, fallbackEmoji = '📁') {
    if (cat?.icon) {
        const iconStr = String(cat.icon);
        if (iconStr.startsWith('http') || iconStr.startsWith('/') || iconStr.startsWith('data:') || iconStr.includes('.')) {
            return `<img src="${iconStr}" alt="${cat.title || ''}" style="width: ${sizePx}px; height: ${sizePx}px; object-fit: cover; border-radius: 14px; display: block;" />`;
        }
        return `<span style="font-size: ${Math.max(20, Math.round(sizePx * 0.58))}px; line-height: 1;">${iconStr}</span>`;
    }
    return `<span style="font-size: ${Math.max(20, Math.round(sizePx * 0.58))}px; line-height: 1;">${fallbackEmoji}</span>`;
}

function syncSelectedCategoryHeroIcon() {
    const badge = document.getElementById('selected-category-badge');
    const subPill = document.getElementById('selected-subcategory-pill');
    if (!badge) return;

    const subUid = document.getElementById('mov-selected-subcategory')?.value;
    const catUid = document.getElementById('mov-selected-category')?.value;
    const subCat = subUid ? cachedCategories.find(c => c.uid === subUid) : null;
    const mainCat = catUid ? cachedCategories.find(c => c.uid === catUid) : null;
    const activeCat = subCat || mainCat;

    if (!activeCat) {
        badge.innerHTML = `<span style="font-size: 1.5rem;">📁</span>`;
    } else {
        badge.innerHTML = renderCategoryIconHtml(activeCat, 48, '📁');
    }

    if (subPill) {
        if (subCat) {
            subPill.style.display = 'inline-flex';
            subPill.innerHTML = `<span>Subcategoría: <strong>${subCat.title}</strong></span>`;
        } else {
            subPill.style.display = 'none';
            subPill.innerHTML = '';
        }
    }
}

function syncTransferFxUi({ syncRateInputFromAmounts = true } = {}) {
    const fxPanel = document.getElementById('tr-fx-panel');
    const fromUid = document.getElementById('tr-from-account')?.value;
    const toUid = document.getElementById('tr-to-account')?.value;
    const fromAcc = cachedAccounts.find(a => a.uid === fromUid);
    const toAcc = cachedAccounts.find(a => a.uid === toUid);

    const fromInfo = getCurrencyInfo(fromAcc?.currencyCode || fromAcc?.currency);
    const toInfo = getCurrencyInfo(toAcc?.currencyCode || toAcc?.currency);
    const isCrossCurrency = Boolean(fromAcc && toAcc && fromInfo.code !== toInfo.code);

    const fromAmtInput = document.getElementById('tr-from-amount');
    const toAmtInput = document.getElementById('tr-to-amount');
    const fxRateInput = document.getElementById('tr-fx-rate');
    const toSymEl = document.getElementById('tr-to-currency-symbol');
    const toLabelEl = document.getElementById('tr-to-amount-label');
    const fxLabelEl = document.getElementById('tr-fx-rate-label');
    const ratePillEl = document.getElementById('tr-implied-rate-pill');

    if (!fxPanel) return;

    if (!isCrossCurrency) {
        fxPanel.style.display = 'none';
        if (toAmtInput && fromAmtInput) {
            toAmtInput.value = fromAmtInput.value;
        }
        return;
    }

    fxPanel.style.display = 'flex';
    if (toSymEl) toSymEl.textContent = toInfo.symbol;
    if (toLabelEl) toLabelEl.textContent = `Entra a destino (${toInfo.code})`;

    const nonBaseIsUsd = fromInfo.code === 'USD' || toInfo.code === 'USD';
    if (fxLabelEl) {
        fxLabelEl.textContent = nonBaseIsUsd
            ? `Tipo de cambio ($ por 1 U$S)`
            : `Tipo de cambio (${fromInfo.symbol} por 1 ${toInfo.symbol})`;
    }

    const fromVal = parseFloat(fromAmtInput?.value);
    const toVal = parseFloat(toAmtInput?.value);

    if (!isNaN(fromVal) && fromVal > 0 && !isNaN(toVal) && toVal > 0) {
        let rate;
        if (fromInfo.code === 'ARS' && toInfo.code === 'USD') {
            rate = fromVal / toVal;
        } else if (fromInfo.code === 'USD' && toInfo.code === 'ARS') {
            rate = toVal / fromVal;
        } else {
            rate = fromVal / toVal;
        }

        if (ratePillEl) {
            const rateFmt = rate.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
            ratePillEl.textContent = nonBaseIsUsd
                ? `TC implícito: 1 U$S = $ ${rateFmt}`
                : `TC implícito: 1 ${toInfo.symbol} = ${fromInfo.symbol} ${rateFmt}`;
        }

        if (syncRateInputFromAmounts && fxRateInput && document.activeElement !== fxRateInput) {
            fxRateInput.value = rate.toFixed(2);
        }
    } else if (ratePillEl) {
        ratePillEl.textContent = 'TC implícito: —';
    }
}

function syncCurrencyIndicators() {
    const type = document.getElementById('mov-current-type')?.value || 'EXPENSE';
    const badge = document.getElementById('form-currency-badge');
    const stdSymbolEl = document.getElementById('std-currency-symbol');
    const trSymbolEl = document.getElementById('tr-currency-symbol');
    const trFromLabel = document.getElementById('tr-from-label');

    if (type === 'TRANSFER') {
        const fromUid = document.getElementById('tr-from-account')?.value;
        const toUid = document.getElementById('tr-to-account')?.value;
        const fromAcc = cachedAccounts.find(a => a.uid === fromUid);
        const toAcc = cachedAccounts.find(a => a.uid === toUid);
        const fromInfo = getCurrencyInfo(fromAcc?.currencyCode || fromAcc?.currency);
        const toInfo = getCurrencyInfo(toAcc?.currencyCode || toAcc?.currency);

        if (trSymbolEl) trSymbolEl.textContent = fromInfo.symbol;
        if (trFromLabel) trFromLabel.textContent = `Sale de origen (${fromInfo.code})`;
        if (badge) {
            badge.textContent = fromInfo.code === toInfo.code
                ? `${fromInfo.code} · ${fromInfo.symbol}`
                : `${fromInfo.code} → ${toInfo.code}`;
        }
        syncTransferFxUi();
    } else {
        const accUid = document.getElementById('mov-account')?.value;
        const acc = cachedAccounts.find(a => a.uid === accUid);
        const info = getCurrencyInfo(acc?.currencyCode || acc?.currency);
        if (stdSymbolEl) stdSymbolEl.textContent = info.symbol;
        if (badge) badge.textContent = `${info.code} · ${info.symbol}`;
    }
}

function setOpenAccountCombo(comboKeyOrNull) {
    openAccountComboKey = comboKeyOrNull;
    document.querySelectorAll('.account-combo-root').forEach(root => {
        const key = root.getAttribute('data-combo-key');
        const menu = root.querySelector('.account-combo-menu');
        if (!menu) return;
        const isOpen = Boolean(comboKeyOrNull && key === comboKeyOrNull);
        menu.style.display = isOpen ? 'flex' : 'none';
        menu.style.flexDirection = 'column';
        menu.style.gap = '0.25rem';
    });
}

function closeSubcategoryModal() {
    activeSubModalParentUid = null;
    const backdrop = document.getElementById('subcategory-modal-backdrop');
    if (backdrop) {
        backdrop.style.display = 'none';
    }
}

function openSubcategoryModal(parentUid) {
    const parentCat = cachedCategories.find(c => c.uid === parentUid);
    if (!parentCat) return;

    const subs = cachedCategories.filter(c => c.parent_uid === parentUid);
    if (subs.length === 0) {
        document.getElementById('mov-selected-subcategory').value = '';
        syncSelectedCategoryHeroIcon();
        return;
    }

    activeSubModalParentUid = parentUid;
    const backdrop = document.getElementById('subcategory-modal-backdrop');
    const header = document.getElementById('subcategory-modal-header');
    const grid = document.getElementById('subcategory-modal-grid');
    const selectedSubUid = document.getElementById('mov-selected-subcategory')?.value || '';

    if (header) {
        header.innerHTML = `
            <div style="width: 48px; height: 48px; border-radius: 12px; background: rgba(59, 130, 246, 0.16); border: 1px solid rgba(59, 130, 246, 0.35); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                ${renderCategoryIconHtml(parentCat, 42, '📁')}
            </div>
            <div style="min-width: 0;">
                <div style="font-size: 1rem; font-weight: 800; color: var(--text);">${parentCat.title || 'Categoría'}</div>
                <div style="font-size: 0.76rem; color: var(--text-muted);">Elegí una subcategoría (${subs.length})</div>
            </div>
        `;
    }

    if (grid) {
        grid.innerHTML = subs.map(sub => {
            const isSelected = sub.uid === selectedSubUid;
            return `
                <button type="button" class="submodal-item" data-uid="${sub.uid}" style="
                    background: ${isSelected ? 'rgba(16, 185, 129, 0.2)' : 'rgba(15, 23, 42, 0.85)'};
                    border: 1.5px solid ${isSelected ? '#10b981' : 'var(--border)'};
                    border-radius: 14px;
                    padding: 0.75rem 0.5rem;
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                    justify-content: center;
                    gap: 0.45rem;
                    cursor: pointer;
                    color: var(--text);
                    text-align: center;
                    transition: all 0.16s;
                ">
                    <div style="width: 68px; height: 68px; border-radius: 14px; background: rgba(255,255,255,0.04); display: flex; align-items: center; justify-content: center; overflow: hidden;">
                        ${renderCategoryIconHtml(sub, 66, '🔹')}
                    </div>
                    <span style="font-size: 0.78rem; font-weight: ${isSelected ? '700' : '600'}; max-width: 100%; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${sub.title || ''}</span>
                </button>
            `;
        }).join('');

        grid.querySelectorAll('.submodal-item').forEach(btn => {
            btn.onclick = () => {
                const subUid = btn.getAttribute('data-uid');
                const currentSub = document.getElementById('mov-selected-subcategory').value;
                document.getElementById('mov-selected-subcategory').value = currentSub === subUid ? '' : subUid;
                syncSelectedCategoryHeroIcon();
                closeSubcategoryModal();
            };
        });
    }

    if (backdrop) {
        backdrop.style.display = 'flex';
    }
}

async function initializeMovementView() {
    const today = new Date().toISOString().split('T')[0];
    document.getElementById('mov-date').value = today;
    document.getElementById('tr-date').value = today;

    try {
        const [accRes, catRes] = await Promise.all([
            fetch('http://localhost:3000/api/accounts'),
            fetch('http://localhost:3000/api/categories')
        ]);

        cachedAccounts = await accRes.json();
        cachedCategories = await catRes.json();

        populateDropdowns();
        setupFormInteractivity();
        syncCurrencyIndicators();
        syncSelectedCategoryHeroIcon();
        await loadRecentMovements();
    } catch (err) {
        console.error('Error inicializando vista de movimientos:', err);
    }
}

function populateDropdowns() {
    renderAllAccountCombos();
    renderCategoryCarousel('expense');
}

function formatAccountBalance(acc) {
    const info = getCurrencyInfo(acc?.currencyCode || acc?.currency);
    const balFmt = Number(acc?.balance || 0).toLocaleString('es-AR', {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
    return { info, text: `${info.code} · ${info.symbol} ${balFmt}` };
}

function renderAllAccountCombos() {
    document.querySelectorAll('.account-combo-root').forEach(root => {
        const targetInputId = root.getAttribute('data-target-input');
        const comboKey = root.getAttribute('data-combo-key');
        const hiddenInput = document.getElementById(targetInputId);
        const selectedContainer = root.querySelector('.account-combo-selected');
        const menuContainer = root.querySelector('.account-combo-menu');
        const triggerBtn = root.querySelector('.account-combo-trigger');

        if (!hiddenInput || !selectedContainer || !menuContainer || !triggerBtn) return;

        const isTransferCombo = comboKey === 'trFrom' || comboKey === 'trTo';
        const availableAccounts = isTransferCombo
            ? cachedAccounts.filter(acc => !acc.type || acc.type !== 'credit_card')
            : cachedAccounts;

        if (availableAccounts.length === 0) {
            selectedContainer.innerHTML = `<span style="font-size: 0.82rem; color: var(--text-muted);">Sin cuentas registradas</span>`;
            menuContainer.innerHTML = '';
            hiddenInput.value = '';
            return;
        }

        if (!hiddenInput.value || !availableAccounts.some(a => a.uid === hiddenInput.value)) {
            if (comboKey === 'trTo' && availableAccounts.length > 1) {
                const fromUid = document.getElementById('tr-from-account')?.value;
                const altAcc = availableAccounts.find(a => a.uid !== fromUid) || availableAccounts[0];
                hiddenInput.value = altAcc.uid;
            } else {
                hiddenInput.value = availableAccounts[0].uid;
            }
        }

        const activeAcc = availableAccounts.find(a => a.uid === hiddenInput.value) || availableAccounts[0];
        const activeBal = formatAccountBalance(activeAcc);

        selectedContainer.innerHTML = `
            <div style="width: 32px; height: 32px; border-radius: 8px; background: rgba(255,255,255,0.05); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                ${renderAccountIconHtml(activeAcc, 32)}
            </div>
            <div style="min-width: 0; flex: 1;">
                <div style="font-size: 0.82rem; font-weight: 700; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${activeAcc.title || 'Cuenta'}</div>
                <div style="font-size: 0.7rem; color: var(--text-muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${activeBal.text}</div>
            </div>
        `;

        menuContainer.innerHTML = availableAccounts.map(acc => {
            const isSelected = acc.uid === activeAcc.uid;
            const bal = formatAccountBalance(acc);
            return `
                <button type="button" class="account-combo-option" data-uid="${acc.uid}" data-type="${acc.type || ''}" style="
                    width: 100%;
                    padding: 0.55rem 0.65rem;
                    border-radius: 9px;
                    border: 1px solid ${isSelected ? 'rgba(59, 130, 246, 0.55)' : 'transparent'};
                    background: ${isSelected ? 'rgba(59, 130, 246, 0.18)' : 'transparent'};
                    color: var(--text);
                    cursor: pointer;
                    display: flex;
                    align-items: center;
                    gap: 0.65rem;
                    text-align: left;
                    box-sizing: border-box;
                ">
                    <div style="width: 32px; height: 32px; border-radius: 8px; background: rgba(255,255,255,0.05); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                        ${renderAccountIconHtml(acc, 32)}
                    </div>
                    <div style="min-width: 0; flex: 1;">
                        <div style="font-size: 0.83rem; font-weight: ${isSelected ? '700' : '600'}; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${acc.title || 'Cuenta'}</div>
                        <div style="font-size: 0.72rem; color: var(--text-muted);">${bal.text}</div>
                    </div>
                </button>
            `;
        }).join('');

        triggerBtn.onclick = (e) => {
            e.stopPropagation();
            setOpenAccountCombo(openAccountComboKey === comboKey ? null : comboKey);
        };

        menuContainer.querySelectorAll('.account-combo-option').forEach(opt => {
            opt.onclick = (e) => {
                e.stopPropagation();
                const uid = opt.getAttribute('data-uid');
                const accType = opt.getAttribute('data-type');
                hiddenInput.value = uid;
                setOpenAccountCombo(null);
                renderAllAccountCombos();
                syncCurrencyIndicators();

                if (comboKey === 'std') {
                    const currentType = document.getElementById('mov-current-type').value;
                    const installmentsContainer = document.getElementById('installments-container');
                    if (accType && accType.toLowerCase() === 'credit_card' && currentType === 'EXPENSE') {
                        installmentsContainer.style.display = 'block';
                    } else {
                        installmentsContainer.style.display = 'none';
                    }
                }
            };
        });
    });
}

function renderCategoryCarousel(catType, { openModalIfHasSubs = false } = {}) {
    const carouselContainer = document.getElementById('category-carousel');
    const selectedInput = document.getElementById('mov-selected-category');
    const subInput = document.getElementById('mov-selected-subcategory');

    carouselContainer.style.display = 'flex';
    carouselContainer.style.flexWrap = 'nowrap';
    carouselContainer.style.overflowX = 'auto';
    carouselContainer.style.gap = '0.65rem';
    carouselContainer.style.paddingBottom = '0.35rem';

    const parents = cachedCategories.filter(c => !c.parent_uid && c.type === catType);

    if (parents.length === 0) {
        carouselContainer.innerHTML = `<span style="font-size: 0.8rem; color: var(--text-muted);">Sin categorías.</span>`;
        selectedInput.value = '';
        subInput.value = '';
        syncSelectedCategoryHeroIcon();
        return;
    }

    if (!selectedInput.value || !parents.some(p => p.uid === selectedInput.value)) {
        selectedInput.value = parents[0].uid;
    }

    let html = '';
    parents.forEach(cat => {
        const isSelected = selectedInput.value === cat.uid;
        const hasSubs = cachedCategories.some(c => c.parent_uid === cat.uid);
        const borderColor = isSelected ? '#3b82f6' : 'var(--border)';
        const bgStyle = isSelected ? 'rgba(59, 130, 246, 0.18)' : 'rgba(15, 23, 42, 0.75)';

        html += `
            <div class="cat-card-item" data-uid="${cat.uid}" style="
                position: relative;
                flex: 0 0 104px;
                width: 104px;
                min-height: 112px;
                background: ${bgStyle};
                border: 1.5px solid ${borderColor};
                border-radius: 15px;
                display: flex;
                flex-direction: column;
                align-items: center;
                justify-content: center;
                gap: 0.4rem;
                cursor: pointer;
                padding: 0.5rem 0.4rem;
                transition: all 0.18s;
                text-align: center;
                box-sizing: border-box;
            " title="${cat.title}">
                ${hasSubs ? `<span style="position: absolute; top: 6px; right: 7px; font-size: 0.65rem; font-weight: 700; color: #93c5fd; background: rgba(59, 130, 246, 0.22); padding: 0.08rem 0.35rem; border-radius: 999px;">+sub</span>` : ''}
                <div style="width: 72px; height: 72px; border-radius: 14px; background: rgba(255,255,255,0.04); display: flex; align-items: center; justify-content: center; overflow: hidden;">
                    ${renderCategoryIconHtml(cat, 70, '📁')}
                </div>
                <span style="font-size: 0.77rem; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 100%; font-weight: ${isSelected ? '700' : '500'};">${cat.title}</span>
            </div>
        `;
    });

    carouselContainer.innerHTML = html;

    document.querySelectorAll('.cat-card-item').forEach(card => {
        card.onclick = () => {
            const uid = card.getAttribute('data-uid');
            const prevUid = selectedInput.value;
            selectedInput.value = uid;
            if (prevUid !== uid) {
                subInput.value = '';
            }
            renderCategoryCarousel(catType, { openModalIfHasSubs: true });
        };
    });

    syncSelectedCategoryHeroIcon();

    if (openModalIfHasSubs && selectedInput.value) {
        openSubcategoryModal(selectedInput.value);
    }
}

function setupFormInteractivity() {
    const tabs = document.querySelectorAll('.mov-tab');
    const currentTypeInput = document.getElementById('mov-current-type');
    const standardSection = document.getElementById('section-standard');
    const transferSection = document.getElementById('section-transfer');
    const installmentsContainer = document.getElementById('installments-container');
    const btnCancelEdit = document.getElementById('btn-cancel-edit');
    const btnToggleForm = document.getElementById('btn-toggle-form');
    const formContainer = document.getElementById('form-collapsible-container');
    const modeTitle = document.getElementById('form-mode-title');

    const fromAmtInput = document.getElementById('tr-from-amount');
    const toAmtInput = document.getElementById('tr-to-amount');
    const fxRateInput = document.getElementById('tr-fx-rate');
    const btnCalcToFromRate = document.getElementById('btn-calc-to-from-rate');
    const btnCalcFromRate = document.getElementById('btn-calc-from-rate');

    const subBackdrop = document.getElementById('subcategory-modal-backdrop');
    const btnCloseSubModal = document.getElementById('btn-close-submodal');
    const btnClearSubCat = document.getElementById('btn-clear-subcat');
    const btnDoneSubCat = document.getElementById('btn-done-subcat');

    if (fromAmtInput) {
        fromAmtInput.addEventListener('input', () => syncTransferFxUi({ syncRateInputFromAmounts: true }));
    }
    if (toAmtInput) {
        toAmtInput.addEventListener('input', () => syncTransferFxUi({ syncRateInputFromAmounts: true }));
    }
    if (fxRateInput) {
        fxRateInput.addEventListener('input', () => syncTransferFxUi({ syncRateInputFromAmounts: false }));
    }

    if (btnCalcToFromRate) {
        btnCalcToFromRate.onclick = () => {
            const fromUid = document.getElementById('tr-from-account')?.value;
            const toUid = document.getElementById('tr-to-account')?.value;
            const fromAcc = cachedAccounts.find(a => a.uid === fromUid);
            const toAcc = cachedAccounts.find(a => a.uid === toUid);
            const fromInfo = getCurrencyInfo(fromAcc?.currencyCode || fromAcc?.currency);
            const toInfo = getCurrencyInfo(toAcc?.currencyCode || toAcc?.currency);

            const fromVal = parseFloat(fromAmtInput?.value);
            const rate = parseFloat(fxRateInput?.value);
            if (isNaN(fromVal) || isNaN(rate) || rate <= 0 || !toAmtInput) return;

            if (fromInfo.code === 'ARS' && toInfo.code === 'USD') {
                toAmtInput.value = (fromVal / rate).toFixed(2);
            } else if (fromInfo.code === 'USD' && toInfo.code === 'ARS') {
                toAmtInput.value = (fromVal * rate).toFixed(2);
            } else {
                toAmtInput.value = (fromVal / rate).toFixed(2);
            }
            syncTransferFxUi({ syncRateInputFromAmounts: false });
        };
    }

    if (btnCalcFromRate) {
        btnCalcFromRate.onclick = () => {
            const fromUid = document.getElementById('tr-from-account')?.value;
            const toUid = document.getElementById('tr-to-account')?.value;
            const fromAcc = cachedAccounts.find(a => a.uid === fromUid);
            const toAcc = cachedAccounts.find(a => a.uid === toUid);
            const fromInfo = getCurrencyInfo(fromAcc?.currencyCode || fromAcc?.currency);
            const toInfo = getCurrencyInfo(toAcc?.currencyCode || toAcc?.currency);

            const toVal = parseFloat(toAmtInput?.value);
            const rate = parseFloat(fxRateInput?.value);
            if (isNaN(toVal) || isNaN(rate) || rate <= 0 || !fromAmtInput) return;

            if (fromInfo.code === 'ARS' && toInfo.code === 'USD') {
                fromAmtInput.value = (toVal * rate).toFixed(2);
            } else if (fromInfo.code === 'USD' && toInfo.code === 'ARS') {
                fromAmtInput.value = (toVal / rate).toFixed(2);
            } else {
                fromAmtInput.value = (toVal * rate).toFixed(2);
            }
            syncTransferFxUi({ syncRateInputFromAmounts: false });
        };
    }

    if (btnCloseSubModal) btnCloseSubModal.onclick = () => closeSubcategoryModal();
    if (btnDoneSubCat) btnDoneSubCat.onclick = () => closeSubcategoryModal();
    if (btnClearSubCat) {
        btnClearSubCat.onclick = () => {
            document.getElementById('mov-selected-subcategory').value = '';
            syncSelectedCategoryHeroIcon();
            closeSubcategoryModal();
        };
    }
    if (subBackdrop) {
        subBackdrop.onclick = (e) => {
            if (e.target === subBackdrop) closeSubcategoryModal();
        };
    }

    document.addEventListener('click', (event) => {
        if (!openAccountComboKey) return;
        const clickedInsideAnyCombo = Array.from(document.querySelectorAll('.account-combo-root'))
            .some(root => root.contains(event.target));
        if (!clickedInsideAnyCombo) {
            setOpenAccountCombo(null);
        }
    });

    btnToggleForm.onclick = () => {
        if (formContainer.style.display === 'none') {
            formContainer.style.display = 'block';
            btnToggleForm.textContent = '✕ Ocultar';
        } else {
            setOpenAccountCombo(null);
            closeSubcategoryModal();
            formContainer.style.display = 'none';
            btnToggleForm.textContent = '+ Nuevo';
        }
    };

    tabs.forEach(tab => {
        tab.onclick = () => {
            setOpenAccountCombo(null);
            closeSubcategoryModal();
            tabs.forEach(t => {
                t.style.background = 'transparent';
                t.style.borderColor = 'transparent';
                t.style.color = 'var(--text-muted)';
            });

            const type = tab.getAttribute('data-type');
            currentTypeInput.value = type;

            if (type === 'EXPENSE') {
                tab.style.background = 'rgba(239, 68, 68, 0.18)';
                tab.style.borderColor = 'rgba(239, 68, 68, 0.55)';
                tab.style.color = '#f87171';
                standardSection.style.display = 'flex';
                transferSection.style.display = 'none';
                renderCategoryCarousel('expense');
            } else if (type === 'INCOME') {
                tab.style.background = 'rgba(16, 185, 129, 0.18)';
                tab.style.borderColor = 'rgba(16, 185, 129, 0.55)';
                tab.style.color = '#34d399';
                standardSection.style.display = 'flex';
                transferSection.style.display = 'none';
                installmentsContainer.style.display = 'none';
                renderCategoryCarousel('income');
            } else if (type === 'TRANSFER') {
                tab.style.background = 'rgba(59, 130, 246, 0.18)';
                tab.style.borderColor = 'rgba(59, 130, 246, 0.55)';
                tab.style.color = '#60a5fa';
                standardSection.style.display = 'none';
                transferSection.style.display = 'flex';
                installmentsContainer.style.display = 'none';
                renderAllAccountCombos();
            }

            syncCurrencyIndicators();
        };
    });

    btnCancelEdit.onclick = () => resetFormToCreateMode();

    document.getElementById('movement-form').onsubmit = async (e) => {
        e.preventDefault();
        const editUid = document.getElementById('edit-uid').value;
        const type = currentTypeInput.value;

        try {
            if (type === 'TRANSFER') {
                const fromAccountUid = document.getElementById('tr-from-account').value;
                const toAccountUid = document.getElementById('tr-to-account').value;
                const fromAmount = parseFloat(document.getElementById('tr-from-amount').value);
                const date = document.getElementById('tr-date').value;
                const comment = document.getElementById('mov-comment').value;

                if (!fromAccountUid || !toAccountUid || isNaN(fromAmount) || fromAmount <= 0) {
                    alert('Completá cuentas y un monto de origen válido.');
                    return;
                }

                if (fromAccountUid === toAccountUid) {
                    alert('Elegí cuentas distintas para origen y destino.');
                    return;
                }

                const fromAcc = cachedAccounts.find(a => a.uid === fromAccountUid);
                const toAcc = cachedAccounts.find(a => a.uid === toAccountUid);
                const fromInfo = getCurrencyInfo(fromAcc?.currencyCode || fromAcc?.currency);
                const toInfo = getCurrencyInfo(toAcc?.currencyCode || toAcc?.currency);
                const isCrossCurrency = fromInfo.code !== toInfo.code;

                let toAmount = fromAmount;
                let exchangeRate = 1;

                if (isCrossCurrency) {
                    const rawToAmt = parseFloat(document.getElementById('tr-to-amount').value);
                    if (isNaN(rawToAmt) || rawToAmt <= 0) {
                        alert('Completá el monto destino en la moneda de la cuenta destino.');
                        return;
                    }
                    toAmount = rawToAmt;
                    exchangeRate = (fromInfo.code === 'ARS' && toInfo.code === 'USD')
                        ? (fromAmount / toAmount)
                        : (fromInfo.code === 'USD' && toInfo.code === 'ARS')
                            ? (toAmount / fromAmount)
                            : (fromAmount / toAmount);
                }

                const payload = {
                    fromAccountUid,
                    toAccountUid,
                    fromAmount,
                    toAmount,
                    exchangeRate,
                    comment,
                    date
                };

                const url = editUid ? `http://localhost:3000/api/transfers/${editUid}` : 'http://localhost:3000/api/transfers';
                const method = editUid ? 'PUT' : 'POST';

                const res = await fetch(url, {
                    method,
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });

                if (!res.ok) throw new Error('Error al guardar transferencia');
                alert(editUid ? '¡Transferencia actualizada!' : '¡Transferencia registrada!');
            } else {
                const account_uid = document.getElementById('mov-account').value;
                const parentCat = document.getElementById('mov-selected-category').value;
                const subCat = document.getElementById('mov-selected-subcategory').value;
                const category_uid = subCat ? subCat : (parentCat ? parentCat : null);
                const amount = parseFloat(document.getElementById('mov-amount').value);
                const tag = document.getElementById('mov-tag').value;
                const date = document.getElementById('mov-date').value;
                const comment = document.getElementById('mov-comment').value;

                if (!account_uid || isNaN(amount)) {
                    alert('Seleccioná cuenta y monto válido.');
                    return;
                }

                const apiType = type === 'INCOME' ? 'INCOME' : 'EXPENSE';
                const selectedAcc = cachedAccounts.find(a => a.uid === account_uid);
                const isCard = selectedAcc && selectedAcc.type && selectedAcc.type.toLowerCase() === 'credit_card';
                const installments = (apiType === 'EXPENSE' && isCard)
                    ? (parseInt(document.getElementById('mov-installments').value) || 1)
                    : 1;

                let url;
                let method;
                let payload;

                if (apiType === 'EXPENSE' && isCard && !editUid) {
                    url = 'http://localhost:3000/api/credit-cards/purchase';
                    method = 'POST';
                    payload = {
                        account_uid,
                        total_amount: amount,
                        installments,
                        purchase_date: date,
                        comment,
                        category_uid,
                        tag
                    };
                } else {
                    url = editUid ? `http://localhost:3000/api/transactions/${editUid}` : 'http://localhost:3000/api/transactions';
                    method = editUid ? 'PUT' : 'POST';
                    payload = {
                        type: apiType,
                        account_uid,
                        category_uid,
                        tag,
                        amount,
                        comment,
                        date,
                        installments
                    };
                }

                const res = await fetch(url, {
                    method,
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });

                if (!res.ok) throw new Error('Error al guardar movimiento');
                alert(editUid ? '¡Movimiento actualizado!' : '¡Movimiento registrado con éxito!');
            }

            resetFormToCreateMode();
            await loadRecentMovements();
        } catch (err) {
            alert('Error: ' + err.message);
        }
    };

    if (modeTitle && !document.getElementById('edit-uid').value) {
        modeTitle.textContent = 'Movimientos';
    }
}

function resetFormToCreateMode() {
    setOpenAccountCombo(null);
    closeSubcategoryModal();
    const form = document.getElementById('movement-form');
    form.reset();
    document.getElementById('edit-uid').value = '';
    document.getElementById('edit-kind').value = '';
    document.getElementById('mov-selected-category').value = '';
    document.getElementById('mov-selected-subcategory').value = '';
    document.getElementById('mov-account').value = '';
    document.getElementById('tr-from-account').value = '';
    document.getElementById('tr-to-account').value = '';
    document.getElementById('tr-to-amount').value = '';
    document.getElementById('tr-fx-rate').value = '';
    document.getElementById('form-mode-title').textContent = 'Movimientos';
    document.getElementById('btn-submit-mov').textContent = 'Registrar Movimiento';
    document.getElementById('btn-cancel-edit').style.display = 'none';

    const today = new Date().toISOString().split('T')[0];
    document.getElementById('mov-date').value = today;
    document.getElementById('tr-date').value = today;

    renderAllAccountCombos();

    const expenseTab = document.querySelector('.mov-tab[data-type="EXPENSE"]');
    if (expenseTab) expenseTab.click();
    syncCurrencyIndicators();
    syncSelectedCategoryHeroIcon();
}

async function loadRecentMovements() {
    const recentDiv = document.getElementById('recent-movements');
    try {
        const [txRes, trRes] = await Promise.all([
            fetch('http://localhost:3000/api/transactions'),
            fetch('http://localhost:3000/api/transfers')
        ]);

        cachedTransactions = await txRes.json();
        cachedTransfers = await trRes.json();

        const combined = [
            ...cachedTransactions.map(t => ({ ...t, kind: 'TX' })),
            ...cachedTransfers.map(tr => ({ ...tr, kind: 'TR', date: tr.date }))
        ].sort((a, b) => new Date(b.date) - new Date(a.date)).slice(0, 6);

        if (combined.length === 0) {
            recentDiv.innerHTML = `<p style="color: var(--text-muted); font-size: 0.9rem;">No hay movimientos registrados.</p>`;
            return;
        }

        let html = `<div style="display: flex; flex-direction: column; gap: 0.5rem;">`;
        combined.forEach(item => {
            const formattedDate = item.date ? item.date.split('T')[0] : '';

            if (item.kind === 'TX') {
                const isInc = item.type === 'INCOME';
                const amountFormatted = Number(item.amountInAccountCurrency || item.amount || 0).toLocaleString('es-AR', {
                    minimumFractionDigits: 2,
                    maximumFractionDigits: 2
                });
                const acc = cachedAccounts.find(a => a.uid === item.account_uid);
                const sym = getCurrencyInfo(acc?.currencyCode || acc?.currency || item.currency).symbol;

                const tagDisplay = item.tag ? ` #${item.tag}` : '';
                const categoryInfo = item.category_title ? `[${item.category_title}${tagDisplay}]` : (item.tag ? `[#${item.tag}]` : '');

                html += `
                    <div style="background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); border-radius: 12px; padding: 0.7rem 0.95rem; display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; flex-wrap: wrap; font-size: 0.86rem;">
                        <div style="min-width: 0;">
                            <div style="display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;">
                                <span style="font-size: 0.72rem; color: var(--text-muted); background: rgba(255,255,255,0.05); padding: 0.14rem 0.45rem; border-radius: 6px;">${formattedDate}</span>
                                <span style="font-weight: 700; color: ${isInc ? '#10b981' : '#ef4444'};">${isInc ? 'Ingreso' : 'Gasto'}</span>
                                <span style="color: var(--text); font-weight: 600;">${item.account_title || acc?.title || ''}</span>
                            </div>
                            <div style="margin-top: 0.22rem; font-size: 0.78rem; color: var(--text-muted);">
                                <span style="color: #60a5fa;">${categoryInfo}</span> ${item.comment ? `· ${item.comment}` : ''}
                            </div>
                        </div>
                        <div style="display: flex; align-items: center; gap: 0.8rem;">
                            <span style="font-weight: 800; font-size: 0.98rem; color: ${isInc ? '#10b981' : '#ef4444'};">${isInc ? '+' : '-'}${sym} ${amountFormatted}</span>
                            <div style="display: flex; gap: 0.35rem;">
                                <button type="button" onclick="window.editMovement('${item.uid}', 'TX')" style="background: rgba(59, 130, 246, 0.18); color: #60a5fa; border: 1px solid rgba(59, 130, 246, 0.35); padding: 0.3rem 0.62rem; border-radius: 7px; cursor: pointer; font-size: 0.75rem; font-weight: 600;">Editar</button>
                                <button type="button" onclick="window.deleteMovement('${item.uid}', 'TX')" style="background: rgba(239, 68, 68, 0.15); color: #f87171; border: 1px solid rgba(239, 68, 68, 0.35); padding: 0.3rem 0.62rem; border-radius: 7px; cursor: pointer; font-size: 0.75rem; font-weight: 600;">Eliminar</button>
                            </div>
                        </div>
                    </div>
                `;
            } else {
                const fromAmtNum = Number(item.fromAmount || 0);
                const toAmtNum = Number(item.toAmount || 0);
                const fromAmt = fromAmtNum.toLocaleString('es-AR', {
                    minimumFractionDigits: 2,
                    maximumFractionDigits: 2
                });
                const toAmt = toAmtNum.toLocaleString('es-AR', {
                    minimumFractionDigits: 2,
                    maximumFractionDigits: 2
                });
                const fromAcc = cachedAccounts.find(a => a.uid === item.fromAccountUid);
                const toAcc = cachedAccounts.find(a => a.uid === item.toAccountUid);
                const fromInfo = getCurrencyInfo(fromAcc?.currencyCode || fromAcc?.currency);
                const toInfo = getCurrencyInfo(toAcc?.currencyCode || toAcc?.currency);
                const isCrossCurrency = fromInfo.code !== toInfo.code;

                let fxDetailHtml = '';
                if (isCrossCurrency && fromAmtNum > 0 && toAmtNum > 0) {
                    const storedRate = parseFloat(item.exchangeRate);
                    const impliedRate = (!isNaN(storedRate) && storedRate > 0)
                        ? storedRate
                        : (fromInfo.code === 'ARS' && toInfo.code === 'USD')
                            ? (fromAmtNum / toAmtNum)
                            : (fromInfo.code === 'USD' && toInfo.code === 'ARS')
                                ? (toAmtNum / fromAmtNum)
                                : (fromAmtNum / toAmtNum);
                    const rateFmt = impliedRate.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
                    const nonBaseIsUsd = fromInfo.code === 'USD' || toInfo.code === 'USD';
                    const rateLabel = nonBaseIsUsd
                        ? `TC tomado: $ ${rateFmt} / U$S`
                        : `TC tomado: ${fromInfo.symbol} ${rateFmt} / ${toInfo.symbol}`;

                    fxDetailHtml = `
                        <div style="margin-top: 0.25rem; font-size: 0.76rem; color: #34d399; font-weight: 600;">
                            Sale: ${fromInfo.symbol} ${fromAmt} (${fromInfo.code}) · Entra en destino: ${toInfo.symbol} ${toAmt} (${toInfo.code}) · ${rateLabel}
                        </div>
                    `;
                }

                html += `
                    <div style="background: rgba(15, 23, 42, 0.65); border: 1px solid var(--border); border-radius: 12px; padding: 0.7rem 0.95rem; display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; flex-wrap: wrap; font-size: 0.86rem;">
                        <div style="min-width: 0;">
                            <div style="display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;">
                                <span style="font-size: 0.72rem; color: var(--text-muted); background: rgba(255,255,255,0.05); padding: 0.14rem 0.45rem; border-radius: 6px;">${formattedDate}</span>
                                <span style="font-weight: 700; color: #60a5fa;">Transferencia</span>
                            </div>
                            <div style="margin-top: 0.22rem; font-size: 0.78rem; color: var(--text);">
                                ${item.from_account_title || fromAcc?.title || 'Origen'} → ${item.to_account_title || toAcc?.title || 'Destino'} ${item.comment ? `<span style="color: var(--text-muted);">(${item.comment})</span>` : ''}
                            </div>
                            ${fxDetailHtml}
                        </div>
                        <div style="display: flex; align-items: center; gap: 0.8rem;">
                            <span style="font-weight: 800; font-size: 0.94rem; color: #60a5fa;">-${fromInfo.symbol} ${fromAmt} → +${toInfo.symbol} ${toAmt}</span>
                            <div style="display: flex; gap: 0.35rem;">
                                <button type="button" onclick="window.editMovement('${item.uid}', 'TR')" style="background: rgba(59, 130, 246, 0.18); color: #60a5fa; border: 1px solid rgba(59, 130, 246, 0.35); padding: 0.3rem 0.62rem; border-radius: 7px; cursor: pointer; font-size: 0.75rem; font-weight: 600;">Editar</button>
                                <button type="button" onclick="window.deleteMovement('${item.uid}', 'TR')" style="background: rgba(239, 68, 68, 0.15); color: #f87171; border: 1px solid rgba(239, 68, 68, 0.35); padding: 0.3rem 0.62rem; border-radius: 7px; cursor: pointer; font-size: 0.75rem; font-weight: 600;">Eliminar</button>
                            </div>
                        </div>
                    </div>
                `;
            }
        });
        html += `</div>`;
        recentDiv.innerHTML = html;
    } catch (err) {
        recentDiv.innerHTML = `<p style="color: #ef4444;">Error al cargar historial: ${err.message}</p>`;
    }
}

window.editMovement = function(uid, kind) {
    setOpenAccountCombo(null);
    closeSubcategoryModal();
    const formContainer = document.getElementById('form-collapsible-container');
    const btnToggleForm = document.getElementById('btn-toggle-form');
    if (formContainer.style.display === 'none') {
        formContainer.style.display = 'block';
        btnToggleForm.textContent = '✕ Ocultar';
    }

    if (kind === 'TX') {
        const tx = cachedTransactions.find(t => t.uid === uid);
        if (!tx) return;
        document.getElementById('edit-uid').value = tx.uid;
        document.getElementById('edit-kind').value = 'TX';

        const targetTab = document.querySelector(`.mov-tab[data-type="${tx.type}"]`);
        if (targetTab) targetTab.click();

        document.getElementById('mov-account').value = tx.account_uid;
        renderAllAccountCombos();
        document.getElementById('mov-amount').value = Number(tx.amountInAccountCurrency || tx.amount || 0).toFixed(2);
        document.getElementById('mov-date').value = tx.date ? tx.date.split('T')[0] : '';
        document.getElementById('mov-comment').value = tx.comment || '';
        document.getElementById('mov-tag').value = tx.tag || '';

        if (tx.category_uid) {
            const cat = cachedCategories.find(c => c.uid === tx.category_uid);
            if (cat) {
                if (cat.parent_uid) {
                    document.getElementById('mov-selected-category').value = cat.parent_uid;
                    document.getElementById('mov-selected-subcategory').value = cat.uid;
                    renderCategoryCarousel(cat.type);
                } else {
                    document.getElementById('mov-selected-category').value = cat.uid;
                    document.getElementById('mov-selected-subcategory').value = '';
                    renderCategoryCarousel(cat.type);
                }
            }
        }
        syncCurrencyIndicators();
        syncSelectedCategoryHeroIcon();
    } else {
        const tr = cachedTransfers.find(t => t.uid === uid);
        if (!tr) return;
        document.getElementById('edit-uid').value = tr.uid;
        document.getElementById('edit-kind').value = 'TR';

        const transferTab = document.querySelector('.mov-tab[data-type="TRANSFER"]');
        if (transferTab) transferTab.click();

        document.getElementById('tr-from-account').value = tr.fromAccountUid;
        document.getElementById('tr-to-account').value = tr.toAccountUid;
        renderAllAccountCombos();
        document.getElementById('tr-from-amount').value = Number(tr.fromAmount || 0).toFixed(2);
        document.getElementById('tr-to-amount').value = Number(tr.toAmount || tr.fromAmount || 0).toFixed(2);
        document.getElementById('tr-date').value = tr.date ? tr.date.split('T')[0] : '';
        document.getElementById('mov-comment').value = tr.comment || '';
        syncCurrencyIndicators();
    }

    document.getElementById('form-mode-title').textContent = 'Editar Movimiento';
    document.getElementById('btn-submit-mov').textContent = 'Guardar Cambios';
    document.getElementById('btn-cancel-edit').style.display = 'block';
    window.scrollTo({ top: 0, behavior: 'smooth' });
};

window.deleteMovement = async function(uid, kind) {
    if (!confirm('¿Estás seguro de eliminar este registro?')) return;
    try {
        const endpoint = kind === 'TX' ? `transactions/${uid}` : `transfers/${uid}`;
        const res = await fetch(`http://localhost:3000/api/${endpoint}`, { method: 'DELETE' });
        if (!res.ok) throw new Error('Error al eliminar');
        await loadRecentMovements();
    } catch (err) {
        alert('Error: ' + err.message);
    }
};