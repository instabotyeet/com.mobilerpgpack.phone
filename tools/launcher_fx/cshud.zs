// A HUD like old Counter-Strike: health and armour bottom left, ammo bottom right. The digits are
// drawn from bars so they stay sharp at any resolution.
class LauncherCSHud : StaticEventHandler
{
	private ui double F(Name n) { let c = CVar.FindCVar(n); return c ? c.GetFloat() : 0; }
	private ui int I(Name n) { let c = CVar.FindCVar(n); return c ? c.GetInt() : 0; }

	// the HUD colour, or a rainbow that turns with time
	private ui Color Tint(double frac)
	{
		if (!I('lfx_cs_rgb')) return I('lfx_cs_color') | 0xff000000;
		double a = (level.maptime + frac) * F('lfx_cs_rgbspeed') * 360.0 / 35.0;
		return Color(255, int(127.5 + 127.5 * cos(a)), int(127.5 + 127.5 * cos(a - 120)), int(127.5 + 127.5 * cos(a + 120)));
	}

	private ui void Bar(Color col, double a, double x, double y, double w, double h)
	{
		Screen.Dim(col, a, int(x), int(y), max(1, int(w)), max(1, int(h)));
	}

	// one seven segment digit, h tall and h * 0.55 wide
	private ui void Digit(int d, double x, double y, double h, Color col, double a)
	{
		// top, upper right, lower right, bottom, lower left, upper left, middle
		static const int Segments[] = { 0x3F, 0x06, 0x5B, 0x4F, 0x66, 0x6D, 0x7D, 0x07, 0x7F, 0x6F };
		int s = Segments[clamp(d, 0, 9)];
		double w = h * 0.55, t = h * 0.13, half = h * 0.5;
		if (s & 0x01) Bar(col, a, x + t, y, w - 2 * t, t);
		if (s & 0x02) Bar(col, a, x + w - t, y + t * 0.6, t, half - t);
		if (s & 0x04) Bar(col, a, x + w - t, y + half + t * 0.4, t, half - t);
		if (s & 0x08) Bar(col, a, x + t, y + h - t, w - 2 * t, t);
		if (s & 0x10) Bar(col, a, x, y + half + t * 0.4, t, half - t);
		if (s & 0x20) Bar(col, a, x, y + t * 0.6, t, half - t);
		if (s & 0x40) Bar(col, a, x + t, y + half - t * 0.5, w - 2 * t, t);
	}

	private ui double NumberWidth(int n, double h)
	{
		String s = String.Format("%d", max(0, n));
		return s.Length() * h * 0.7;
	}

	private ui void Number(int n, double x, double y, double h, Color col, double a)
	{
		String s = String.Format("%d", max(0, n));
		for (int k = 0; k < s.Length(); k++)
		{
			Digit(s.ByteAt(k) - 48, x + k * h * 0.7 + 2, y + 2, h, Color(0, 0, 0), a * 0.6);
			Digit(s.ByteAt(k) - 48, x + k * h * 0.7, y, h, col, a);
		}
	}

	// ---------------- kill stars ----------------

	int stars, bornAt, chain;

	private int Setting(Name n) { let c = CVar.FindCVar(n); return c ? c.GetInt() : 0; }

	override void WorldLoaded(WorldEvent e)
	{
		if (!e.IsSaveGame && !e.IsReopen && !Setting('lfx_star_keep')) stars = 0;
		bornAt = -1000;
		chain = 0;
	}

	override void WorldThingDied(WorldEvent e)
	{
		Actor dead = e.Thing;
		if (!dead || !dead.bIsMonster || dead.bFriendly || !Setting('lfx_star')) return;
		Actor source = e.DamageSource ? e.DamageSource : dead.target;
		let p = players[consoleplayer];
		if (!source || source != p.mo) return;

		let window = CVar.FindCVar('lfx_star_chain');
		chain = chain > 0 && level.maptime - bornAt <= window.GetFloat() * 35 ? min(chain + 1, 5) : 1;
		stars++;
		bornAt = level.maptime;
		let volume = CVar.FindCVar('lfx_star_volume').GetFloat();
		if (volume > 0) p.mo.A_StartSound(String.Format("lfx/kill%d", chain), CHAN_AUTO, CHANF_UI | CHANF_LOCAL | CHANF_NOPAUSE, volume, ATTN_NONE);
	}

	private ui void Star(int frame, double cx, double cy, double size, double alpha)
	{
		let tex = TexMan.CheckForTexture(String.Format("graphics/lfx/star%d.png", frame), TexMan.Type_Any);
		if (!tex.IsValid()) return;
		Screen.DrawTexture(tex, false, cx - size * 0.5, cy - size * 0.5, DTA_DestWidthF, size, DTA_DestHeightF, size,
			DTA_TopLeft, true, DTA_Alpha, alpha);
	}

	private ui void DrawStars(double frac)
	{
		if (!I('lfx_star') || stars <= 0) return;
		double h = Screen.GetHeight() / 16.0 * clamp(F('lfx_cs_size'), 0.5, 2.5);
		double margin = F('lfx_cs_margin') * Screen.GetHeight() / 720.0;
		int vx, vy, vw, vh;
		[vx, vy, vw, vh] = Screen.GetViewWindow();
		double y = vy + vh - margin - h * (I('lfx_cs_bars') ? 1.3 : 1.0);
		double left = vx + margin;
		// just past the armour number
		double block = h * 0.9 + 3 * h * 0.7;
		double x = left + block * 2 + h * 1.1 + F('lfx_star_x') * Screen.GetHeight() / 720.0;
		double cy = y + h * 0.55 - F('lfx_star_y') * Screen.GetHeight() / 720.0;
		double size = h * 2.0 * clamp(F('lfx_star_size'), 0.4, 3.0);
		double step = size * 0.62;

		int most = clamp(I('lfx_star_row'), 1, 15);
		bool row = stars <= most;
		int shown = row ? stars : 1;

		// the newest one comes out large and settles, running through its six pictures
		double age = level.maptime + frac - bornAt;
		double span = max(0.1, F('lfx_star_anim')) * 35.0;
		double t = clamp(age / span, 0.0, 1.0);

		for (int i = 0; i < shown; i++)
		{
			bool fresh = i == shown - 1 && t < 1.0;
			double cx = x + size * 0.3 + i * step;
			if (!fresh) Star(6, cx, cy, size, 0.95);
			else
			{
				double pop = t < 0.35 ? 0.3 + (t / 0.35) * 1.5 : 1.8 - (t - 0.35) / 0.65 * 0.8;
				Star(1 + min(5, int(t * 6)), cx, cy, size * pop, min(1.0, 0.4 + t * 3));
			}
		}
		if (!row)
		{
			Color col = Tint(frac);
			double nx = x + size * 0.72;
			// a small cross, then how many
			for (int k = -3; k <= 3; k++)
			{
				Bar(col, 0.9, nx + h * 0.2 + k * h * 0.045, cy + k * h * 0.045, h * 0.1, h * 0.1);
				Bar(col, 0.9, nx + h * 0.2 - k * h * 0.045, cy + k * h * 0.045, h * 0.1, h * 0.1);
			}
			Number(stars, nx + h * 0.55, cy - h * 0.5, h, col, 0.95);
		}
	}

	override void RenderOverlay(RenderEvent e)
	{
		if (automapactive || gamestate != GS_LEVEL) return;
		DrawStars(e.FracTic);
		if (!I('lfx_cshud')) return;
		let p = players[consoleplayer];
		let mo = p.mo;
		if (!mo) return;

		double h = Screen.GetHeight() / 16.0 * clamp(F('lfx_cs_size'), 0.5, 2.5);
		double a = clamp(F('lfx_cs_alpha'), 0.1, 1.0);
		Color col = Tint(e.FracTic);
		Color red = I('lfx_cs_red') | 0xff000000;
		double margin = F('lfx_cs_margin') * Screen.GetHeight() / 720.0;
		bool bars = I('lfx_cs_bars') != 0;
		int back = I('lfx_cs_back');

		int vx, vy, vw, vh;
		[vx, vy, vw, vh] = Screen.GetViewWindow();
		double y = vy + vh - margin - h * (bars ? 1.3 : 1.0);
		double left = vx + margin;
		double t = h * 0.13;

		// health: a cross, the number, a bar under it
		int hp = max(0, p.health);
		let armor = BasicArmor(mo.FindInventory("BasicArmor"));
		int ap = armor ? armor.Amount : 0;
		Color hpcol = hp <= I('lfx_cs_lowhp') ? red : col;
		double block = h * 0.9 + 3 * h * 0.7;
		if (back) Screen.Dim(Color(0, 0, 0), 0.35, int(left - h * 0.2), int(y - h * 0.2), int(block * 2 + h * 0.9), int(h * (bars ? 1.6 : 1.4)));
		Bar(hpcol, a, left + h * 0.25, y + h * 0.15, h * 0.2, h * 0.7);
		Bar(hpcol, a, left, y + h * 0.4, h * 0.7, h * 0.2);
		Number(hp, left + h * 0.9, y, h, hpcol, a);
		if (bars)
		{
			Bar(Color(0, 0, 0), a * 0.6, left, y + h * 1.15, block, t);
			Bar(hpcol, a, left, y + h * 1.15, block * min(1.0, hp / 100.0), t);
		}

		// armour: a shield
		double x = left + block + h * 0.5;
		Bar(col, a, x, y + h * 0.12, h * 0.7, h * 0.4);
		Bar(col, a, x + h * 0.08, y + h * 0.52, h * 0.54, h * 0.16);
		Bar(col, a, x + h * 0.18, y + h * 0.68, h * 0.34, h * 0.14);
		Bar(col, a, x + h * 0.28, y + h * 0.82, h * 0.14, h * 0.1);
		Number(ap, x + h * 0.9, y, h, col, a);
		if (bars)
		{
			Bar(Color(0, 0, 0), a * 0.6, x, y + h * 1.15, block, t);
			Bar(col, a, x, y + h * 1.15, block * min(1.0, ap / 100.0), t);
		}

		// ammo: what is loaded | what a full load or the pocket holds
		let weapon = p.ReadyWeapon;
		if (!weapon) return;
		int now = -1, most = 0;
		bool loading = false;
		let gun = LauncherCSGun(weapon);
		if (gun)
		{
			if (gun.MagSize() <= 0) return;
			now = max(0, gun.MagSize() - gun.spent);
			most = gun.MagSize();
			let psp = p.FindPSprite(PSP_WEAPON);
			loading = psp && psp.CurState == gun.FindState("Reload");
		}
		else if (weapon.Ammo1)
		{
			now = weapon.Ammo1.Amount;
			most = weapon.Ammo1.MaxAmount;
		}
		if (now < 0) return;

		Color ammocol = (loading || now <= most / 5) ? red : col;
		double wide = NumberWidth(now, h) + NumberWidth(most, h) + h * 0.6;
		x = vx + vw - margin - wide;
		if (back) Screen.Dim(Color(0, 0, 0), 0.35, int(x - h * 0.2), int(y - h * 0.2), int(wide + h * 0.4), int(h * (bars ? 1.6 : 1.4)));
		Number(now, x, y, h, ammocol, a);
		Bar(col, a, x + NumberWidth(now, h) + h * 0.15, y, t * 0.7, h);
		Number(most, x + NumberWidth(now, h) + h * 0.55, y, h, col, a);
		if (bars)
		{
			Bar(Color(0, 0, 0), a * 0.6, x, y + h * 1.15, wide, t);
			Bar(ammocol, a, x, y + h * 1.15, wide * min(1.0, double(now) / max(1, most)), t);
		}
	}
}
