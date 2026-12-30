// A HUD like old Counter-Strike: health and armour bottom left, ammo bottom right. The digits are
// drawn from bars so they stay sharp at any resolution.
class LauncherCSHud : StaticEventHandler
{
	private ui double F(Name n) { let c = CVar.FindCVar(n); return c ? c.GetFloat() : 0; }
	private ui int I(Name n) { let c = CVar.FindCVar(n); return c ? c.GetInt() : 0; }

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

	override void RenderOverlay(RenderEvent e)
	{
		if (!I('lfx_cshud') || automapactive || gamestate != GS_LEVEL) return;
		let p = players[consoleplayer];
		let mo = p.mo;
		if (!mo) return;

		double h = Screen.GetHeight() / 16.0 * clamp(F('lfx_cs_size'), 0.5, 2.5);
		double a = clamp(F('lfx_cs_alpha'), 0.1, 1.0);
		Color col = I('lfx_cs_color') | 0xff000000;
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
