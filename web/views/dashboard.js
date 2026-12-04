export async function render() {
    const container = document.getElementById('app-view');
    const now = new Date();
    const defaultMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;

    container.innerHTML = `
        <div class="view-card">
            <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 1rem; margin-bottom: 1.25rem;">
                <div>
                    <h2 style="margin: 0;">Panel de Control</h2>
                    <p style="margin: 0.2rem 0 0; color: var(--text-muted); font-size: 0.86rem;">Lectura visual de tu mes y tendencias.</p>
                </div>
                <div style="display: flex; align-items: center; gap: 0.5rem;">
                    <input type="month" id="dash-month-picker" value="${defaultMonth}" style="padding: 0.4rem 0.65rem; border-radius: 8px; border: 1px solid var(--border); background: var(--bg); color: var(--text); font-size: 0.88rem;">
                    <button id="dash-refresh-btn" type="button" title="Actualizar" style="padding: 0.4rem 0.75rem; border-radius: 8px; border: 1px solid var(--border); background: rgba(59, 130, 246, 0.16); color: var(--text); cursor: pointer; font-size: 0.85rem;">↻</button>
                </div>
            </div>

            <div id="dashboard-content" class="loading">Cargando métricas...</div>
        </div>
    `;

    let accounts = [];
    let transactions = [];
    let categories = [];

    const palette = ['#3b82f6', '#f97316', '#a855f7', '#06b6d4', '#eab308'];

    function formatShortMoney(num, prefix = '$') {
        const val = Number.isFinite(num) ? num : 0;
        const abs = Math.abs(val);
        const sign = val < 0 ? '-' : '';
        if (abs >= 1_000_000) {
            return `${sign}${prefix} ${(abs / 1_000_000).toLocaleString('es-AR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })}M`;
        }
        return `${sign}${prefix} ${abs.toLocaleString('es-AR', { minimumFractionDigits: 0, maximumFractionDigits: 0 })}`;
    }

    function formatExactMoney(num, prefix = '$') {
        const val = Number.isFinite(num) ? num : 0;
        return `${prefix} ${val.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
    }

    function parseTxDate(tx) {
        const raw = String(tx.date || tx.createdAt || '').slice(0, 10);
        return /^\d{4}-\d{2}-\d{2}$/.test(raw) ? raw : '';
    }

    function getTxAmount(tx) {
        const raw = tx.amountInAccountCurrency ?? tx.amount ?? 0;
        const num = Number(raw);
        return Number.isFinite(num) ? num : 0;
    }

    function classifyTx(tx) {
        const rawType = String(tx.type || tx.operationType || tx.kind || '').toLowerCase();
        if (rawType.includes('inc') || rawType.includes('ing') || rawType === 'credit') return 'income';
        if (rawType.includes('exp') || rawType.includes('gast') || rawType === 'debit') return 'expense';
        if (rawType.includes('transf')) return 'transfer';

        const amt = getTxAmount(tx);
        if (amt > 0) return 'income';
        if (amt < 0) return 'expense';
        return 'other';
    }

    function renderIconBadge(icon, fallbackText = '📁', size = 28) {
        if (icon && (icon.startsWith('http') || icon.startsWith('/') || icon.startsWith('data:') || icon.includes('.'))) {
            return `<img src="${icon}" alt="${fallbackText}" style="width: ${size}px; height: ${size}px; object-fit: cover; border-radius: 8px; display: block;" />`;
        }
        const glyph = icon && icon.trim() ? icon.trim() : fallbackText;
        return `<span style="font-size: ${Math.round(size * 0.6)}px; line-height: 1; display: inline-flex; align-items: center; justify-content: center;">${glyph}</span>`;
    }

    function getLastNMonths(ymStr, count = 6) {
        const [yStr, mStr] = ymStr.split('-');
        const year = Number(yStr) || new Date().getFullYear();
        const month = (Number(mStr) || 1) - 1;

        const result = [];
        for (let i = count - 1; i >= 0; i--) {
            const d = new Date(year, month - i, 1);
            const ym = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
            const label = d.toLocaleDateString('es-AR', { month: 'short' }).replace('.', '');
            result.push({ ym, label: label.charAt(0).toUpperCase() + label.slice(1) });
        }
        return result;
    }

    function buildGroupedBarChartSvg(monthsData) {
        const width = 520;
        const height = 210;
        const padLeft = 10;
        const padRight = 10;
        const padTop = 18;
        const padBottom = 34;
        const plotW = width - padLeft - padRight;
        const plotH = height - padTop - padBottom;

        const maxVal = Math.max(1, ...monthsData.flatMap(m => [m.inc, m.exp]));
        const groupW = plotW / Math.max(1, monthsData.length);
        const barW = Math.min(18, Math.max(8, groupW * 0.24));
        const gap = 5;

        const gridLines = [0.25, 0.5, 0.75, 1].map(ratio => {
            const y = padTop + plotH * (1 - ratio);
            return `<line x1="${padLeft}" y1="${y.toFixed(1)}" x2="${width - padRight}" y2="${y.toFixed(1)}" stroke="rgba(148,163,184,0.12)" stroke-dasharray="4 4" stroke-width="1" />`;
        }).join('');

        const groups = monthsData.map((m, idx) => {
            const cx = padLeft + groupW * idx + groupW / 2;
            const incH = (m.inc / maxVal) * plotH;
            const expH = (m.exp / maxVal) * plotH;

            const incY = padTop + plotH - incH;
            const expY = padTop + plotH - expH;

            const incX = cx - barW - gap / 2;
            const expX = cx + gap / 2;

            return `
                <g>
                    <title>${m.label} (${m.ym}) · Ingresos: ${formatExactMoney(m.inc, '$')} · Gastos: ${formatExactMoney(m.exp, '$')}</title>
                    <rect x="${incX.toFixed(1)}" y="${incY.toFixed(1)}" width="${barW.toFixed(1)}" height="${Math.max(2, incH).toFixed(1)}" rx="5" fill="#10b981">
                        <animate attributeName="height" from="0" to="${Math.max(2, incH).toFixed(1)}" dur="0.45s" fill="freeze" />
                        <animate attributeName="y" from="${(padTop + plotH).toFixed(1)}" to="${incY.toFixed(1)}" dur="0.45s" fill="freeze" />
                    </rect>
                    <rect x="${expX.toFixed(1)}" y="${expY.toFixed(1)}" width="${barW.toFixed(1)}" height="${Math.max(2, expH).toFixed(1)}" rx="5" fill="#ef4444">
                        <animate attributeName="height" from="0" to="${Math.max(2, expH).toFixed(1)}" dur="0.45s" fill="freeze" />
                        <animate attributeName="y" from="${(padTop + plotH).toFixed(1)}" to="${expY.toFixed(1)}" dur="0.45s" fill="freeze" />
                    </rect>
                    <text x="${cx.toFixed(1)}" y="${height - 10}" text-anchor="middle" fill="#94a3b8" font-size="11" font-family="sans-serif">${m.label}</text>
                </g>
            `;
        }).join('');

        return `
            <svg viewBox="0 0 ${width} ${height}" style="width: 100%; height: auto; display: block; overflow: visible;">
                ${gridLines}
                <line x1="${padLeft}" y1="${padTop + plotH}" x2="${width - padRight}" y2="${padTop + plotH}" stroke="rgba(148,163,184,0.25)" stroke-width="1" />
                ${groups}
            </svg>
        `;
    }

    function buildDonutChartSvg(items, totalExpense, centerLabel) {
        const size = 148;
        const cx = size / 2;
        const cy = size / 2;
        const radius = 50;
        const strokeWidth = 16;
        const circumference = 2 * Math.PI * radius;

        if (!items.length || totalExpense <= 0) {
            return `
                <svg viewBox="0 0 ${size} ${size}" style="width: ${size}px; height: ${size}px; flex-shrink: 0;">
                    <circle cx="${cx}" cy="${cy}" r="${radius}" fill="none" stroke="rgba(148,163,184,0.15)" stroke-width="${strokeWidth}" />
                    <text x="${cx}" y="${cy + 4}" text-anchor="middle" fill="#94a3b8" font-size="11" font-family="sans-serif">Sin gastos</text>
                </svg>
            `;
        }

        let accRatio = 0;
        const slices = items.map((item, i) => {
            const ratio = item.amount / totalExpense;
            const dashLen = ratio * circumference;
            const dashOffset = -accRatio * circumference;
            const color = palette[i % palette.length];
            accRatio += ratio;

            return `
                <circle
                    cx="${cx}"
                    cy="${cy}"
                    r="${radius}"
                    fill="none"
                    stroke="${color}"
                    stroke-width="${strokeWidth}"
                    stroke-dasharray="${dashLen.toFixed(2)} ${circumference.toFixed(2)}"
                    stroke-dashoffset="${dashOffset.toFixed(2)}"
                    transform="rotate(-90 ${cx} ${cy})"
                >
                    <title>${item.title}: ${formatExactMoney(item.amount, '$')} (${Math.round(ratio * 100)}%)</title>
                </circle>
            `;
        }).join('');

        return `
            <svg viewBox="0 0 ${size} ${size}" style="width: ${size}px; height: ${size}px; flex-shrink: 0;">
                <circle cx="${cx}" cy="${cy}" r="${radius}" fill="none" stroke="rgba(148,163,184,0.12)" stroke-width="${strokeWidth}" />
                ${slices}
                <text x="${cx}" y="${cy - 3}" text-anchor="middle" fill="#94a3b8" font-size="10" font-family="sans-serif">Total</text>
                <text x="${cx}" y="${cy + 13}" text-anchor="middle" fill="#f1f5f9" font-size="12" font-weight="700" font-family="sans-serif">${centerLabel}</text>
            </svg>
        `;
    }

    function renderDashboardView() {
        const contentDiv = document.getElementById('dashboard-content');
        const picker = document.getElementById('dash-month-picker');
        const selectedMonth = (picker && picker.value) || defaultMonth;

        let totalArs = 0;
        let totalUsd = 0;
        accounts.forEach(acc => {
            const balance = Number(acc.balance !== undefined ? acc.balance : (acc.balance_cents || 0));
            const currency = String(acc.currency || acc.currencyCode || 'ARS').toUpperCase();
            if (currency.includes('USD') || currency.includes('US$')) {
                totalUsd += balance;
            } else {
                totalArs += balance;
            }
        });

        const monthTxs = transactions.filter(tx => parseTxDate(tx).startsWith(selectedMonth));
        let monthIncome = 0;
        let monthExpense = 0;

        monthTxs.forEach(tx => {
            const kind = classifyTx(tx);
            const absAmt = Math.abs(getTxAmount(tx));
            if (kind === 'income') monthIncome += absAmt;
            else if (kind === 'expense') monthExpense += absAmt;
        });

        const monthNet = monthIncome - monthExpense;
        const flowTotal = Math.max(1, monthIncome + monthExpense);
        const incRatio = Math.round((monthIncome / flowTotal) * 100);
        const expRatio = 100 - incRatio;

        const months6 = getLastNMonths(selectedMonth, 6).map(m => {
            let inc = 0;
            let exp = 0;
            transactions.forEach(tx => {
                if (!parseTxDate(tx).startsWith(m.ym)) return;
                const kind = classifyTx(tx);
                const absAmt = Math.abs(getTxAmount(tx));
                if (kind === 'income') inc += absAmt;
                else if (kind === 'expense') exp += absAmt;
            });
            return { ...m, inc, exp };
        });

        const barChartSvg = buildGroupedBarChartSvg(months6);

        // Cuentas en píldoras visuales
        const accountPillsHtml = accounts.length === 0
            ? `<span style="color: var(--text-muted); font-size: 0.85rem;">Sin cuentas</span>`
            : accounts.map(acc => {
                const title = acc.title || acc.name || 'Cuenta';
                const bal = Number(acc.balance !== undefined ? acc.balance : (acc.balance_cents || 0));
                const curr = String(acc.currency || acc.currencyCode || 'ARS').toUpperCase();
                const sym = (curr.includes('USD') || curr.includes('US$')) ? 'U$S' : '$';
                const icon = acc.icon || acc.iconUrl || '';
                return `
                    <div style="display: flex; align-items: center; gap: 0.65rem; padding: 0.55rem 0.75rem; border-radius: 12px; background: rgba(15, 23, 42, 0.75); border: 1px solid var(--border); min-width: 155px;">
                        <div style="width: 34px; height: 34px; border-radius: 10px; background: rgba(59, 130, 246, 0.14); display: flex; align-items: center; justify-content: center; flex-shrink: 0;">
                            ${renderIconBadge(icon, '🏦', 28)}
                        </div>
                        <div style="min-width: 0;">
                            <div style="font-size: 0.78rem; color: var(--text-muted); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${title}</div>
                            <div style="font-size: 0.92rem; font-weight: 700; color: ${bal >= 0 ? '#f1f5f9' : '#ef4444'};">${formatShortMoney(bal, sym)}</div>
                        </div>
                    </div>
                `;
            }).join('');

        // Top categorías con íconos y dona SVG
        const subToParent = new Map();
        const parentMap = new Map();
        categories.forEach(c => {
            if (!c.parent_uid) parentMap.set(c.uid, c);
            else subToParent.set(c.uid, c.parent_uid);
        });

        const expenseByParent = new Map();
        monthTxs.forEach(tx => {
            if (classifyTx(tx) !== 'expense') return;
            const catUid = tx.category_uid || tx.categoryUid;
            if (!catUid) return;
            const rootUid = parentMap.has(catUid) ? catUid : (subToParent.get(catUid) || catUid);
            expenseByParent.set(rootUid, (expenseByParent.get(rootUid) || 0) + Math.abs(getTxAmount(tx)));
        });

        const topCategories = Array.from(expenseByParent.entries())
            .map(([uid, amount]) => {
                const catObj = parentMap.get(uid);
                return {
                    uid,
                    title: catObj?.title || 'Sin categoría',
                    icon: catObj?.icon || catObj?.iconUrl || '',
                    amount
                };
            })
            .sort((a, b) => b.amount - a.amount)
            .slice(0, 5);

        const totalTopExpense = topCategories.reduce((sum, c) => sum + c.amount, 0);
        const donutSvg = buildDonutChartSvg(topCategories, totalTopExpense, formatShortMoney(totalTopExpense, '$'));

        const categoryLegendHtml = topCategories.length === 0
            ? `<p style="margin: 0; color: var(--text-muted); font-size: 0.85rem;">Sin gastos en este mes.</p>`
            : topCategories.map((cat, idx) => {
                const color = palette[idx % palette.length];
                const pct = totalTopExpense > 0 ? Math.round((cat.amount / totalTopExpense) * 100) : 0;
                return `
                    <div style="display: flex; align-items: center; justify-content: space-between; gap: 0.6rem; padding: 0.35rem 0.5rem; border-radius: 8px; background: rgba(15, 23, 42, 0.55);">
                        <div style="display: flex; align-items: center; gap: 0.55rem; min-width: 0;">
                            <span style="width: 10px; height: 10px; border-radius: 50%; background: ${color}; flex-shrink: 0;"></span>
                            <div style="width: 26px; height: 26px; border-radius: 7px; background: rgba(255,255,255,0.04); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                                ${renderIconBadge(cat.icon, '📁', 24)}
                            </div>
                            <span style="font-size: 0.83rem; color: var(--text); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${cat.title}</span>
                        </div>
                        <div style="display: flex; align-items: center; gap: 0.45rem; flex-shrink: 0;">
                            <span style="font-size: 0.74rem; color: var(--text-muted);">${pct}%</span>
                            <span style="font-size: 0.83rem; font-weight: 700; color: var(--text);">${formatShortMoney(cat.amount, '$')}</span>
                        </div>
                    </div>
                `;
            }).join('');

        // Últimos 5 movimientos compactos con ícono de categoría
        const recentSource = monthTxs.length > 0 ? monthTxs : transactions;
        const recentTxs = [...recentSource]
            .sort((a, b) => parseTxDate(b).localeCompare(parseTxDate(a)))
            .slice(0, 5);

        const recentHtml = recentTxs.length === 0
            ? `<p style="margin: 0; color: var(--text-muted); font-size: 0.85rem;">Sin movimientos.</p>`
            : recentTxs.map(tx => {
                const kind = classifyTx(tx);
                const absAmt = Math.abs(getTxAmount(tx));
                const sign = kind === 'income' ? '+' : (kind === 'expense' ? '-' : '');
                const color = kind === 'income' ? '#10b981' : (kind === 'expense' ? '#ef4444' : 'var(--text)');
                const catUid = tx.category_uid || tx.categoryUid;
                const catObj = catUid ? categories.find(c => c.uid === catUid) : null;
                const label = tx.comment || tx.description || catObj?.title || tx.category_title || 'Movimiento';
                const dateStr = parseTxDate(tx).slice(5); // MM-DD más limpio

                return `
                    <div style="display: flex; justify-content: space-between; align-items: center; gap: 0.6rem; padding: 0.45rem 0.65rem; border-radius: 8px; background: rgba(15, 23, 42, 0.55); border: 1px solid var(--border); font-size: 0.83rem;">
                        <div style="display: flex; align-items: center; gap: 0.55rem; min-width: 0;">
                            <div style="width: 26px; height: 26px; border-radius: 7px; background: rgba(255,255,255,0.04); display: flex; align-items: center; justify-content: center; flex-shrink: 0; overflow: hidden;">
                                ${renderIconBadge(catObj?.icon || '', kind === 'income' ? '↗' : '↘', 22)}
                            </div>
                            <div style="min-width: 0;">
                                <div style="color: var(--text); font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${label}</div>
                                <div style="color: var(--text-muted); font-size: 0.72rem;">${dateStr}</div>
                            </div>
                        </div>
                        <div style="color: ${color}; font-weight: 700; white-space: nowrap;">
                            ${sign}${formatShortMoney(absAmt, '$')}
                        </div>
                    </div>
                `;
            }).join('');

        contentDiv.innerHTML = `
            <div style="display: flex; flex-direction: column; gap: 1.15rem;">
                <!-- Fila 1: Saldos + Pulso del mes -->
                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 0.9rem;">
                    <div class="metric-box">
                        <h3>Liquidez ARS</h3>
                        <p>${formatShortMoney(totalArs, '$')}</p>
                        <small style="color: var(--text-muted); font-size: 0.74rem;">${formatExactMoney(totalArs, '$')}</small>
                    </div>
                    <div class="metric-box">
                        <h3>Liquidez USD</h3>
                        <p>U$S ${totalUsd.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}</p>
                        <small style="color: var(--text-muted); font-size: 0.74rem;">Ahorro / divisa</small>
                    </div>
                    <div class="metric-box" style="grid-column: span 2;">
                        <div style="display: flex; justify-content: space-between; align-items: baseline; flex-wrap: wrap; gap: 0.5rem;">
                            <h3>Balance del mes (${selectedMonth})</h3>
                            <strong style="font-size: 1.35rem; color: ${monthNet >= 0 ? '#10b981' : '#ef4444'};">
                                ${monthNet >= 0 ? '+' : ''}${formatShortMoney(monthNet, '$')}
                            </strong>
                        </div>
                        <div style="margin-top: 0.65rem; height: 10px; border-radius: 999px; background: rgba(255,255,255,0.06); overflow: hidden; display: flex;">
                            <div style="width: ${incRatio}%; background: #10b981;"></div>
                            <div style="width: ${expRatio}%; background: #ef4444;"></div>
                        </div>
                        <div style="display: flex; justify-content: space-between; margin-top: 0.45rem; font-size: 0.78rem;">
                            <span style="color: #10b981;">● Ingresos ${formatShortMoney(monthIncome, '$')} (${incRatio}%)</span>
                            <span style="color: #ef4444;">● Gastos ${formatShortMoney(monthExpense, '$')} (${expRatio}%)</span>
                        </div>
                    </div>
                </div>

                <!-- Tira visual de cuentas -->
                <div style="display: flex; gap: 0.65rem; overflow-x: auto; padding-bottom: 0.2rem;">
                    ${accountPillsHtml}
                </div>

                <!-- Fila 2: Gráfico de tendencia 6 meses + Dona de categorías con íconos -->
                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(310px, 1fr)); gap: 1rem;">
                    <div style="background: rgba(15, 23, 42, 0.55); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.1rem; display: flex; flex-direction: column; gap: 0.75rem;">
                        <div style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem;">
                            <h3 style="margin: 0; font-size: 0.98rem;">Tendencia 6 meses</h3>
                            <div style="display: flex; gap: 0.75rem; font-size: 0.75rem; color: var(--text-muted);">
                                <span><strong style="color:#10b981;">■</strong> Ingresos</span>
                                <span><strong style="color:#ef4444;">■</strong> Gastos</span>
                            </div>
                        </div>
                        ${barChartSvg}
                    </div>

                    <div style="background: rgba(15, 23, 42, 0.55); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.1rem; display: flex; flex-direction: column; gap: 0.75rem;">
                        <h3 style="margin: 0; font-size: 0.98rem;">Dónde se fue el gasto</h3>
                        <div style="display: flex; align-items: center; gap: 1rem; flex-wrap: wrap;">
                            ${donutSvg}
                            <div style="flex: 1; min-width: 170px; display: flex; flex-direction: column; gap: 0.4rem;">
                                ${categoryLegendHtml}
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Fila 3: Últimos movimientos compactos -->
                <div style="background: rgba(15, 23, 42, 0.55); border: 1px solid var(--border); border-radius: var(--radius); padding: 1.1rem; display: flex; flex-direction: column; gap: 0.65rem;">
                    <h3 style="margin: 0; font-size: 0.98rem;">Actividad reciente</h3>
                    <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 0.5rem;">
                        ${recentHtml}
                    </div>
                </div>
            </div>
        `;
    }

    async function loadData() {
        const contentDiv = document.getElementById('dashboard-content');
        contentDiv.innerHTML = `<p class="loading">Cargando métricas...</p>`;

        try {
            const [accountsRes, transactionsRes, categoriesRes] = await Promise.all([
                fetch('http://localhost:3000/api/accounts'),
                fetch('http://localhost:3000/api/transactions?limit=5000'),
                fetch('http://localhost:3000/api/categories')
            ]);

            if (!accountsRes.ok || !transactionsRes.ok) {
                throw new Error('Error al conectar con los servicios del backend');
            }

            accounts = await accountsRes.json();
            transactions = await transactionsRes.json();
            categories = categoriesRes.ok ? await categoriesRes.json() : [];

            renderDashboardView();
        } catch (error) {
            console.error('Error cargando el dashboard:', error);
            contentDiv.innerHTML = `
                <p style="color: #ef4444;">No se pudieron cargar las métricas: ${error.message}</p>
            `;
        }
    }

    const picker = document.getElementById('dash-month-picker');
    if (picker) {
        picker.onchange = () => renderDashboardView();
    }

    const refreshBtn = document.getElementById('dash-refresh-btn');
    if (refreshBtn) {
        refreshBtn.onclick = () => loadData();
    }

    await loadData();
}