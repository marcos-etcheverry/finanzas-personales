import http from 'http';
import fs from 'fs';
import path from 'path';
import { db } from '../db';

function parseJsonBody(req: http.IncomingMessage): Promise<any> {
  return new Promise((resolve, reject) => {
    let body = '';
    req.on('data', chunk => { body += chunk.toString(); });
    req.on('end', () => {
      try {
        resolve(body ? JSON.parse(body) : {});
      } catch (err) {
        reject(err);
      }
    });
  });
}

function saveBase64ImageIfPresent(imageBase64?: string, imageName?: string): string | null {
  if (!imageBase64 || !imageName) return null;
  const matches = imageBase64.match(/^data:([A-Za-z-+\/]+);base64,(.+)$/);
  if (!matches || matches.length !== 3) return null;

  const buffer = Buffer.from(matches[2], 'base64');
  const safeFileName = `acc_${Date.now()}_${imageName.replace(/[^a-zA-Z0-9.]/g, '_')}`;
  const uploadPath = path.join(__dirname, '../../../web/uploads', safeFileName);
  fs.mkdirSync(path.dirname(uploadPath), { recursive: true });
  fs.writeFileSync(uploadPath, buffer);
  return `uploads/${safeFileName}`;
}

export async function handleAccountsRoutes(req: http.IncomingMessage, res: http.ServerResponse, pathname: string): Promise<boolean> {
  if (!pathname.startsWith('/api/accounts')) {
    return false;
  }

  // --- PUT /api/accounts/reorder (Actualizar orden por Drag & Drop si se usa) ---
  if (req.method === 'PUT' && pathname === '/api/accounts/reorder') {
    try {
      const body = await parseJsonBody(req);
      const items = Array.isArray(body.items) ? body.items : [];
      if (items.length === 0) {
        res.writeHead(400, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ error: 'Se requiere un array "items" con { uid, position }.' }));
        return true;
      }

      const now = new Date().toISOString();
      const updateStmt = db.prepare(`
        UPDATE account
        SET position = ?, modified = ?
        WHERE uid = ? AND isRemoved = 0
      `);

      const runBatch = db.transaction((rows: Array<{ uid: string; position: number }>) => {
        for (const row of rows) {
          if (row && typeof row.uid === 'string' && Number.isFinite(Number(row.position))) {
            updateStmt.run(Number(row.position), now, row.uid);
          }
        }
      });

      runBatch(items);
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ success: true, updated: items.length }));
    } catch (err: any) {
      res.writeHead(400, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ error: err.message }));
    }
    return true;
  }

  const accountIdMatch = pathname.match(/^\/api\/accounts\/(acc_.+)$/);
  const accountUid = accountIdMatch ? accountIdMatch[1] : null;

  // --- GET /api/accounts ---
  if (req.method === 'GET' && !accountUid) {
    try {
      const accounts = db.prepare(`
        SELECT 
          a.uid as id,
          a.uid, 
          a.title as name,
          a.title,
          a.type,
          a.currencyCode as currency,
          a.currencyCode,
          COALESCE(a.icon, a.image_path) as icon,
          a.image_path,
          a.color,
          a.include_in_balance,
          COALESCE(b.value, 0) as balance_cents,
          COALESCE(b.value, 0) as balance,
          a.position,
          a.closing_day,
          a.due_day
        FROM account a
        LEFT JOIN account_balance b ON a.uid = b.account_uid
        WHERE a.isRemoved = 0 AND a.isActive = 1 
        ORDER BY a.position ASC, a.title ASC
      `).all();
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify(accounts));
    } catch (err: any) {
      res.writeHead(500, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ error: err.message }));
    }
    return true;
  }

  // --- POST /api/accounts ---
  if (req.method === 'POST' && !accountUid) {
    try {
      const body = await parseJsonBody(req);
      const {
        title, name, type, currencyCode, currency, balance,
        closing_day, due_day, image_path, icon, color,
        include_in_balance, position, imageBase64, imageName
      } = body;

      const finalTitle = title || name;
      const finalType = type || 'cash';
      const finalCurrency = currencyCode || currency || 'ARS';
      const finalBalance = balance !== undefined ? balance : 0;
      const finalClosingDay = closing_day !== undefined ? closing_day : null;
      const finalDueDay = due_day !== undefined ? due_day : null;

      const uploadedPath = saveBase64ImageIfPresent(imageBase64, imageName);
      const finalIcon = uploadedPath || icon || image_path || null;
      const finalImagePath = uploadedPath || image_path || icon || null;

      const maxPosRow = db.prepare(`
        SELECT COALESCE(MAX(position), 0) as maxPos
        FROM account
        WHERE isRemoved = 0
      `).get() as any;
      const nextPosition = position !== undefined ? Number(position) : ((maxPosRow?.maxPos || 0) + 1);

      const uid = 'acc_' + Date.now();
      const now = new Date().toISOString();

      const createAccountTransaction = db.transaction(() => {
        db.prepare(`
          INSERT INTO account (uid, created, modified, title, type, currencyCode, closing_day, due_day, image_path, icon, color, position, include_in_balance)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        `).run(
          uid, now, now, finalTitle, finalType, finalCurrency,
          finalClosingDay, finalDueDay, finalImagePath, finalIcon,
          color || null, nextPosition, include_in_balance !== undefined ? include_in_balance : 1
        );

        const balUid = 'bal_' + Date.now();
        db.prepare(`
          INSERT INTO account_balance (uid, account_uid, value, updated_at)
          VALUES (?, ?, ?, ?)
        `).run(balUid, uid, finalBalance, now);

        return {
          id: uid, uid, name: finalTitle, title: finalTitle, type: finalType,
          currency: finalCurrency, currencyCode: finalCurrency,
          closing_day: finalClosingDay, due_day: finalDueDay,
          image_path: finalImagePath, icon: finalIcon, color: color || null,
          balance: finalBalance, position: nextPosition, created: now
        };
      });

      const newAccount = createAccountTransaction();
      res.writeHead(201, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify(newAccount));
    } catch (err: any) {
      res.writeHead(400, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ error: err.message }));
    }
    return true;
  }

  // --- PUT /api/accounts/:id ---
  if (req.method === 'PUT' && accountUid) {
    try {
      const body = await parseJsonBody(req);
      const {
        name, title, type, currency, currencyCode, balance, initialBalance,
        color, include_in_balance, position, closing_day, due_day,
        icon, image_path, imageBase64, imageName
      } = body;

      const account = db.prepare('SELECT * FROM account WHERE uid = ?').get(accountUid) as any;
      if (!account) {
        res.writeHead(404, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ error: 'Cuenta no encontrada.' }));
        return true;
      }

      const uploadedPath = saveBase64ImageIfPresent(imageBase64, imageName);
      const finalIcon = uploadedPath
        || (icon !== undefined ? icon : (image_path !== undefined ? image_path : (account.icon || account.image_path)));
      const finalImagePath = uploadedPath
        || (image_path !== undefined ? image_path : (icon !== undefined ? icon : (account.image_path || account.icon)));

      const finalName = title !== undefined ? title : (name !== undefined ? name : account.title);
      const finalCurrency = currencyCode !== undefined ? currencyCode : (currency !== undefined ? currency : account.currencyCode);
      const finalBalance = balance !== undefined ? balance : (initialBalance !== undefined ? initialBalance : null);
      const finalColor = color !== undefined ? color : account.color;
      const finalInclude = include_in_balance !== undefined ? include_in_balance : account.include_in_balance;
      const finalPosition = position !== undefined ? Number(position) : account.position;
      const finalClosingDay = closing_day !== undefined ? closing_day : account.closing_day;
      const finalDueDay = due_day !== undefined ? due_day : account.due_day;
      const now = new Date().toISOString();
      const finalType = type !== undefined ? type : account.type;

      const updateAccountTransaction = db.transaction(() => {
        db.prepare(`
          UPDATE account 
          SET modified = ?, title = ?, type = ?, currencyCode = ?, icon = ?, image_path = ?, color = ?, include_in_balance = ?, position = ?, closing_day = ?, due_day = ?
          WHERE uid = ?
        `).run(
          now, finalName, finalType, finalCurrency, finalIcon, finalImagePath,
          finalColor, finalInclude, finalPosition, finalClosingDay, finalDueDay, accountUid
        );

        if (finalBalance !== null) {
          db.prepare(`
            UPDATE account_balance 
            SET value = ?, updated_at = ?
            WHERE account_uid = ?
          `).run(finalBalance, now, accountUid);
        }
      });

      updateAccountTransaction();

      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ success: true, uid: accountUid }));
    } catch (err: any) {
      res.writeHead(400, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ error: err.message }));
    }
    return true;
  }

  // --- DELETE /api/accounts/:id ---
  if (req.method === 'DELETE' && accountUid) {
    try {
      const deleteTransaction = db.transaction(() => {
        db.prepare('DELETE FROM account_balance WHERE account_uid = ?').run(accountUid);
        const info = db.prepare('DELETE FROM account WHERE uid = ?').run(accountUid);
        return info.changes;
      });

      const changes = deleteTransaction();

      if (changes === 0) {
        res.writeHead(404, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ error: 'Tarjeta o cuenta no encontrada en la base de datos.' }));
        return true;
      }

      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ success: true }));
    } catch (err: any) {
      res.writeHead(400, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ error: err.message }));
    }
    return true;
  }

  return false;
}