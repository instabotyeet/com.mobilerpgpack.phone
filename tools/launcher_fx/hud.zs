// Health bars over monsters, the killfeed and the level stats of the Android launcher.

class LauncherBar
{
	Actor who;
	int full, last;
	double ghost, shown;	// health the white trail and the bar stand at
	int hitTime;
	bool seen;
}

class LauncherKill
{
	String killer, victim, weapon;
	TextureID killerFrames[8], victimFrames[8];
	int killerCount, victimCount;
	bool byPlayer;
	int born, streak;
}

class LauncherHudHandler : StaticEventHandler
{
	Array<LauncherBar> bars;
	Array<LauncherKill> kills;
	int lastKillTime, streak;
	// level stats: kills, items, secrets as they were, and when each last went up
	int statHad[3], statTime[3];

	override void WorldLoaded(WorldEvent e)
	{
		bars.Clear();
		kills.Clear();
		lastKillTime = 0;
		streak = 0;
		for (int i = 0; i < 3; i++)
		{
			statHad[i] = 0;
			statTime[i] = -1000;
		}
	}

	private void WatchStats()
	{
		int now[3];
		now[0] = level.killed_monsters;
		now[1] = level.found_items;
		now[2] = level.found_secrets;
		for (int i = 0; i < 3; i++)
		{
			if (now[i] != statHad[i]) statTime[i] = level.maptime;
			statHad[i] = now[i];
		}
	}

	private static clearscope double F(String name)
	{
		let c = CVar.FindCVar(name);
		return c ? c.GetFloat() : 0;
	}

	private static clearscope int I(String name)
	{
		let c = CVar.FindCVar(name);
		return c ? c.GetInt() : 0;
	}

	// ---------------- play side ----------------

	private int Find(Actor who)
	{
		for (int i = 0; i < bars.Size(); i++) if (bars[i].who == who) return i;
		return -1;
	}

	private LauncherBar Track(Actor who)
	{
		int i = Find(who);
		if (i >= 0) return bars[i];
		let bar = new("LauncherBar");
		bar.who = who;
		bar.full = max(1, max(who.SpawnHealth(), who.health));
		bar.last = who.health;
		bar.ghost = bar.shown = who.health;
		bar.hitTime = -100000;
		bars.Push(bar);
		return bar;
	}

	override void WorldThingDamaged(WorldEvent e)
	{
		if (!I("lfx_hp") || !e.Thing || !e.Thing.bIsMonster) return;
		let bar = Track(e.Thing);
		bar.hitTime = level.maptime;
		// the health from before this hit, for a monster not watched until now
		int before = e.Thing.health + e.Damage;
		if (bar.ghost < before) bar.ghost = bar.shown = before;
		bar.full = max(bar.full, before);
	}

	override void WorldTick()
	{
		WatchStats();
		PlayerPawn mo = players[consoleplayer].mo;
		if (!mo) return;
		if (!I("lfx_hp"))
		{
			bars.Clear();
			return;
		}

		double range = F("lfx_hp_range");
		bool refresh = level.maptime % 4 == 0;
		if (refresh)
		{
			let it = ThinkerIterator.Create("Actor");
			Actor other;
			while (other = Actor(it.Next()))
			{
				if (!other.bIsMonster || other.bFriendly || other.health <= 0 || other.Distance3D(mo) > range) continue;
				Track(other);
			}
		}

		int anim = I("lfx_hp_anim");
		for (int i = bars.Size() - 1; i >= 0; i--)
		{
			let bar = bars[i];
			Actor a = bar.who;
			// a dead one stays until its bar has run empty
			if (!a || (a.health <= 0 && (bar.ghost <= 0.5 || level.maptime - bar.hitTime > 35))
				|| (refresh && a.Distance3D(mo) > range))
			{
				bars.Delete(i);
				continue;
			}
			double now = max(0, a.health);
			if (a.health != bar.last)
			{
				if (a.health < bar.last) bar.hitTime = level.maptime;
				bar.last = a.health;
				bar.full = max(bar.full, a.health);
			}
			bar.shown = anim == 1 ? now : bar.shown + (now - bar.shown) * 0.45;
			if (bar.ghost < bar.shown) bar.ghost = bar.shown;
			else if (level.maptime - bar.hitTime > 12) bar.ghost = max(bar.shown, bar.ghost - bar.full * 0.025);
			if (refresh) bar.seen = mo.CheckSight(a, SF_IGNOREVISIBILITY);
		}
	}

	// the walking pictures of an actor, facing the viewer
	private int Walk(Actor who, LauncherKill kill, bool killer)
	{
		if (!who) return 0;
		int count = 0;
		State s = who.FindState("See");
		if (!s) s = who.SpawnState;
		State first = s;
		int last = -1;
		for (int i = 0; s && i < 32 && count < 8; i++)
		{
			TextureID tex = s.GetSpriteTexture(0);
			if (tex.IsValid() && int(tex) != last)
			{
				last = int(tex);
				if (killer) kill.killerFrames[count] = tex;
				else kill.victimFrames[count] = tex;
				count++;
			}
			s = s.NextState;
			if (s == first) break;
		}
		return count;
	}

	// the CS model walking, seen from the side and facing the other name; the sprite otherwise
	private int Model(Actor who, LauncherKill kill, bool killer)
	{
		for (int f = 0; f < 4; f++)
		{
			TextureID tex = who.CSPicture(f, killer ? 6 : 2);
			if (!tex.IsValid()) return Walk(who, kill, killer);
			if (killer) kill.killerFrames[f] = tex;
			else kill.victimFrames[f] = tex;
		}
		return 4;
	}

	override void WorldThingDied(WorldEvent e)
	{
		Actor dead = e.Thing;
		if (!I("lfx_kf") || !dead) return;
		PlayerInfo me = players[consoleplayer];
		bool isPlayer = dead.player != null;
		if (!isPlayer && (!dead.bIsMonster || dead.bFriendly)) return;

		Actor source = e.DamageSource ? e.DamageSource : dead.target;
		bool mine = source && source.player && source != dead;
		if (I("lfx_kf_mine") && !mine && !isPlayer) return;

		let kill = new("LauncherKill");
		kill.born = level.maptime;
		kill.byPlayer = mine;
		if (isPlayer)
		{
			kill.victim = dead.player.GetUserName();
		}
		else
		{
			kill.victim = dead.GetTag();
		}
		kill.victimCount = Model(dead, kill, false);

		if (source && source != dead)
		{
			kill.killer = source.player ? source.player.GetUserName() : source.GetTag();
			kill.killerCount = Model(source, kill, true);
			if (source.player && source.player.ReadyWeapon) kill.weapon = source.player.ReadyWeapon.GetTag();
		}

		if (mine && source.player == me)
		{
			streak = level.maptime - lastKillTime <= 35 * 4 && lastKillTime > 0 ? streak + 1 : 1;
			lastKillTime = level.maptime;
			kill.streak = streak;
		}

		kills.Insert(0, kill);
		while (kills.Size() > 8) kills.Delete(kills.Size() - 1);
	}

	// ---------------- ui side ----------------

	private static ui Color Rainbow(double turn)
	{
		double h = (turn - floor(turn)) * 6.0;
		double x = 1.0 - abs(h % 2.0 - 1.0);
		double r = 0, g = 0, b = 0;
		if (h < 1) { r = 1; g = x; }
		else if (h < 2) { r = x; g = 1; }
		else if (h < 3) { g = 1; b = x; }
		else if (h < 4) { g = x; b = 1; }
		else if (h < 5) { r = x; b = 1; }
		else { r = 1; b = x; }
		return Color(255, int(80 + 175 * r), int(80 + 175 * g), int(80 + 175 * b));
	}

	private static ui Color Picked(String name)
	{
		int v = I(name);
		return Color(255, (v >> 16) & 255, (v >> 8) & 255, v & 255);
	}

	private static ui TextureID Glyph(int code)
	{
		return TexMan.CheckForTexture(String.Format("graphics/lfx/font/%d.png", code), TexMan.Type_Any);
	}

	private static ui double TextWidth(String text, double height)
	{
		double width = 0;
		uint length = text.CodePointCount();
		int at = 0;
		for (uint n = 0; n < length; n++)
		{
			int code, next;
			[code, next] = text.GetNextCodePoint(at);
			at = next;
			TextureID tex = Glyph(code);
			if (tex.IsValid())
			{
				Vector2 glyph = TexMan.GetScaledSize(tex);
				width += (glyph.x - 7) * height / 64.0;
			}
			else width += height * 0.28;
		}
		return width;
	}

	// hue < 0 uses the colour given, otherwise every letter takes its own colour of the rainbow
	private static ui void Text(String text, double x, double y, double height, Color shade, double alpha, double hue = -1)
	{
		uint length = text.CodePointCount();
		int at = 0;
		for (uint n = 0; n < length; n++)
		{
			int code, next;
			[code, next] = text.GetNextCodePoint(at);
			at = next;
			TextureID tex = Glyph(code);
			if (!tex.IsValid())
			{
				x += height * 0.28;
				continue;
			}
			Vector2 glyph = TexMan.GetScaledSize(tex);
			double wide = glyph.x * height / 64.0;
			Screen.DrawTexture(tex, false, x, y, DTA_DestWidthF, wide, DTA_DestHeightF, height, DTA_TopLeft, true,
				DTA_Color, hue < 0 ? shade : Rainbow(hue + n * 0.07), DTA_Alpha, alpha);
			x += wide - 7 * height / 64.0;
		}
	}

	private static ui void Box(double x, double y, double w, double h, Color shade, double alpha)
	{
		if (w >= 0.5 && h >= 0.5 && alpha > 0) Screen.Dim(shade, clamp(alpha, 0.0, 1.0), int(x + 0.5), int(y + 0.5), int(w + 0.5), max(1, int(h + 0.5)));
	}

	// A box with round corners and, if wanted, slanted ends, painted in thin rows.
	// thick > 0 paints only its edge. fade > 0 lets it die away towards one side.
	private static ui void Shape(double x, double y, double w, double h, double radius, double slant, Color shade, double alpha,
		double thick = 0, int fade = 0)
	{
		if (w < 1 || h < 1 || alpha <= 0) return;
		radius = clamp(radius, 0.0, min(w, h) * 0.5);
		int top = int(y + 0.5), bottom = int(y + h + 0.5);
		int step = (radius < 1 && slant == 0) ? max(1, bottom - top) : max(1, (bottom - top) / 24);
		for (int row = top; row < bottom; row += step)
		{
			int tall = min(step, bottom - row);
			double mid = row + tall * 0.5 - y;
			double edge = min(mid, h - mid), inset = 0;
			if (radius >= 1 && edge < radius) inset = radius - sqrt(max(0.0, radius * radius - (radius - edge) * (radius - edge)));
			double left = x + inset + slant * (0.5 - mid / h), wide = w - inset * 2;
			if (thick > 0 && mid > thick && mid < h - thick)
			{
				Screen.Dim(shade, alpha, int(left), row, max(1, int(thick + 0.5)), tall);
				Screen.Dim(shade, alpha, int(left + wide - thick + 0.5), row, max(1, int(thick + 0.5)), tall);
			}
			else if (fade != 0)
			{
				for (int k = 0; k < 16; k++)
				{
					double a = (k + 0.5) / 16.0;
					if (fade < 0) a = 1.0 - a;	// solid on the left
					int from = int(left + wide * k / 16.0), to = int(left + wide * (k + 1) / 16.0);
					if (to > from) Screen.Dim(shade, alpha * a * a * (3.0 - 2.0 * a), from, row, to - from, tall);
				}
			}
			else Screen.Dim(shade, clamp(alpha, 0.0, 1.0), int(left + 0.5), row, max(1, int(wide + 0.5)), tall);
		}
	}

	override void RenderOverlay(RenderEvent e)
	{
		if (automapactive) return;
		if (I("lfx_hp")) DrawBars(e);
		if (I("lfx_kf")) DrawFeed(e.FracTic);
		if (I("lfx_st")) DrawStats(e.FracTic);
	}

	// The CS HUD's bar digits, plus the letters the stats need, on a 4 x 6 grid.
	// Every stroke is four digits: from x y to x y.
	private static clearscope String CsStrokes(int code)
	{
		switch (code)
		{
		case 48: return "0040 4046 4606 0600";
		case 49: return "4046";
		case 50: return "0040 4043 4303 0306 0646";
		case 51: return "0040 4046 4606 0343";
		case 52: return "0003 0343 4046";
		case 53: return "4000 0003 0343 4346 4606";
		case 54: return "4000 0006 0646 4643 4303";
		case 55: return "0040 4046";
		case 56: return "0040 4046 4606 0600 0343";
		case 57: return "4303 0300 0040 4046 4606";
		case 67: return "4000 0006 0646";
		case 69: return "4000 0006 0646 0333";
		case 73: return "0040 2026 0646";
		case 75: return "0006 0340 0346";
		case 76: return "0006 0646";
		case 77: return "0600 0023 2340 4046";
		case 82: return "0600 0040 4043 4303 1346";
		case 83: return "4000 0003 0343 4346 4606";
		case 84: return "0040 2026";
		case 47: return "4006";
		case 58: return "2122 2425";
		}
		return "";
	}

	private static clearscope double CsWidth(String text, double height)
	{
		return text.Length() * height * 0.62;
	}

	private static ui void CsText(String text, double x, double y, double height, Color shade, double alpha, double hue = -1)
	{
		double unit = height * 0.12, t = max(2.0, height * 0.12);
		for (uint n = 0; n < text.Length(); n++)
		{
			String strokes = CsStrokes(text.ByteAt(n));
			Color col = hue < 0 ? shade : Rainbow(hue + n * 0.07);
			double left = x + n * height * 0.62, top = y + height * 0.12;
			for (int pass = 0; pass < 2; pass++)
			{
				double off = pass ? 0 : max(1.0, height * 0.06);
				for (uint s = 0; s + 4 <= strokes.Length(); s += 5)
				{
					double ax = strokes.ByteAt(s) - 48, ay = strokes.ByteAt(s + 1) - 48;
					double bx = strokes.ByteAt(s + 2) - 48, by = strokes.ByteAt(s + 3) - 48;
					int steps = (ax == bx || ay == by) ? 1 : 8;
					for (int k = 0; k < steps; k++)
					{
						double px = ax + (bx - ax) * k / double(steps), py = ay + (by - ay) * k / double(steps);
						double wide = steps == 1 ? abs(bx - ax) * unit : 0, tall = steps == 1 ? abs(by - ay) * unit : 0;
						double qx = steps == 1 ? min(ax, bx) : px, qy = steps == 1 ? min(ay, by) : py;
						Box(left + qx * unit + off, top + qy * unit + off, wide + t, tall + t,
							pass ? col : Color(255, 0, 0, 0), pass ? alpha : alpha * 0.6);
					}
				}
			}
		}
	}

	private ui void DrawStats(double frac)
	{
		double base = Screen.GetHeight() / 1080.0;
		double height = 34 * base * F("lfx_st_size");
		double pad = height * 0.3;
		int corner = I("lfx_st_pos");
		bool onRight = corner == 1 || corner == 3;
		bool fromBottom = corner >= 2;
		int anim = I("lfx_st_anim");
		double opacity = F("lfx_st_alpha");
		double seconds = (level.maptime + frac) / 35.0;
		double hue = I("lfx_st_rgb") ? seconds * 0.35 : -1;

		String names[4], values[4];
		int changed[4];
		bool complete[4];
		int rows = 0;
		static const String shows[] = { "lfx_st_kills", "lfx_st_items", "lfx_st_secrets" };
		static const String labels[] = { "KILLS", "ITEMS", "SECRETS" };
		int have[3], total[3];
		have[0] = level.killed_monsters; total[0] = level.total_monsters;
		have[1] = level.found_items; total[1] = level.total_items;
		have[2] = level.found_secrets; total[2] = level.total_secrets;
		for (int i = 0; i < 3; i++)
		{
			if (!I(shows[i])) continue;
			names[rows] = labels[i];
			values[rows] = String.Format("%d/%d", have[i], total[i]);
			changed[rows] = statTime[i];
			complete[rows] = total[i] > 0 && have[i] >= total[i];
			rows++;
		}
		if (I("lfx_st_time"))
		{
			int t = level.maptime / 35;
			names[rows] = "TIME";
			values[rows] = t >= 3600 ? String.Format("%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60) : String.Format("%d:%02d", t / 60, t % 60);
			changed[rows] = -1000;	// the clock changes all the time: it stays still
			complete[rows] = false;
			rows++;
		}
		if (rows == 0) return;

		bool cs = I("lfx_st_csfont");
		double labelWidth = 0, valueWidth = 0;
		for (int i = 0; i < rows; i++)
		{
			labelWidth = max(labelWidth, cs ? CsWidth(names[i], height) : TextWidth(names[i], height));
			valueWidth = max(valueWidth, cs ? CsWidth(values[i], height) : TextWidth(values[i], height));
		}
		double step = height * 1.15;
		double width = labelWidth + valueWidth + pad * 4;
		double tall = rows * step + pad * 2;
		double margin = 16 * base;
		double x = onRight ? Screen.GetWidth() - margin - width : margin;
		double offset = F("lfx_st_offy") * base;
		double y = fromBottom ? Screen.GetHeight() * 0.78 - tall - offset : margin + offset;

		if (I("lfx_st_back")) Box(x, y, width, tall, Color(255, 0, 0, 0), opacity * 0.45);

		for (int i = 0; i < rows; i++)
		{
			double line = y + pad + i * step;
			Color label = Picked("lfx_st_color");
			Color value = complete[i] ? Picked("lfx_st_donecolor") : Color(255, 255, 255, 255);

			// just gone up: 1 at the change, down to 0
			double age = level.maptime + frac - changed[i];
			double fresh = clamp(1.0 - age / 24.0, 0.0, 1.0);
			double grow = 1.0, slide = 0, shake = 0;
			if (fresh > 0 && anim > 0)
			{
				Color flash = Picked("lfx_st_flashcolor");
				value = Color(255, int(value.r + (flash.r - value.r) * fresh), int(value.g + (flash.g - value.g) * fresh),
					int(value.b + (flash.b - value.b) * fresh));
				if (anim == 1) grow = 1.0 + 0.6 * fresh * fresh;			// pop
				else if (anim == 2) slide = -step * 0.8 * fresh * fresh;	// drop in
				else if (anim == 3) shake = sin(age * 120) * height * 0.25 * fresh;
				Box(x, line, width, height, flash, opacity * 0.35 * fresh);
			}

			if (cs) CsText(names[i], x + pad, line, height, label, opacity, hue);
			else Text(names[i], x + pad, line, height, label, opacity, hue);
			double size = height * grow;
			double at = x + width - pad - (cs ? CsWidth(values[i], size) : TextWidth(values[i], size));
			if (!onRight) at = x + pad * 3 + labelWidth;
			if (cs) CsText(values[i], at + shake, line + slide - (size - height) * 0.5, size, value, opacity);
			else Text(values[i], at + shake, line + slide - (size - height) * 0.5, size, value, opacity);
		}
	}

	private ui void DrawBars(RenderEvent e)
	{
		PlayerInfo p = players[consoleplayer];
		if (!p.mo || bars.Size() == 0) return;

		int vx, vy, vw, vh;
		[vx, vy, vw, vh] = Screen.GetViewWindow();
		double aspect = double(Screen.GetWidth()) / max(1, Screen.GetHeight());
		double half = tan(clamp(p.FOV, 10.0, 170.0) * 0.5);
		double tany = aspect >= 4.0 / 3.0 ? half * 0.75 : half / aspect;
		double tanx = tany * aspect;
		double stretch = level.pixelstretch > 0 ? level.pixelstretch : 1.2;
		double flat = cos(e.ViewPitch), down = sin(e.ViewPitch) * stretch;
		double length = sqrt(flat * flat + down * down);
		double c = flat / length, d = down / length;
		double yc = cos(e.ViewAngle), ys = sin(e.ViewAngle);
		Vector3 forward = (yc * c, ys * c, -d);
		Vector3 right = (ys, -yc, 0);
		Vector3 up = (yc * d, ys * d, c);

		bool outside = p.camera != p.mo;
		double aimx = vx + vw * 0.5, aimy = vy + vh * 0.5;
		if (outside)
		{
			aimx += F("lfx_aim_x") * vw * 0.5;
			aimy -= F("lfx_aim_y") * vh * 0.5;
		}

		int style = I("lfx_hp_type");
		int mode = I("lfx_hp_colormode");
		int show = I("lfx_hp_show");
		int anim = I("lfx_hp_anim");
		double base = Screen.GetHeight() / 1080.0;
		double opacity = F("lfx_hp_alpha");
		double seconds = (level.maptime + e.FracTic) / 35.0;
		double hue = seconds * F("lfx_hp_rgbspeed");

		for (int i = 0; i < bars.Size(); i++)
		{
			let bar = bars[i];
			Actor a = bar.who;
			if (!a || !bar.seen) continue;
			int since = level.maptime - bar.hitTime;
			if (show == 1 && since > 35 * 4) continue;

			Vector3 at = a.prev + (a.pos - a.prev) * e.FracTic;
			if ((at - a.pos).Length() > 128) at = a.pos;

			// the size of its standing picture, so the bar does not jump as it walks
			double tall = a.height, wide = a.radius * 2;
			if (a.SpawnState)
			{
				TextureID tex = a.SpawnState.GetSpriteTexture(0);
				if (tex.IsValid())
				{
					Vector2 size = TexMan.GetScaledSize(tex);
					Vector2 off = TexMan.GetScaledOffset(tex);
					tall = max(tall, off.y * a.scale.y);
					wide = size.x * a.scale.x;
				}
			}

			Vector3 to = level.Vec3Diff(e.ViewPos, at + (0, 0, tall + F("lfx_hp_height")));
			to.z *= stretch;
			double depth = to dot forward;
			if (depth < 8) continue;
			double sx = vx + vw * 0.5 * (1.0 + (to dot right) / depth / tanx);
			double sy = vy + vh * 0.5 * (1.0 - (to dot up) / depth / tany);
			double unit = vw * 0.5 / (depth * tanx);
			double w = clamp(wide * unit, 34 * base, 420 * base) * F("lfx_hp_width");
			if (sx < vx - w || sx > vx + vw + w || sy < vy - vh * 0.5 || sy > vy + vh) continue;
			// a monster right in front has its head above the screen: keep the bar in view
			sy = max(sy, vy + 90 * base);
			if (show == 2 && (abs(aimx - sx) > w * 0.6 + 20 * base || aimy < sy - 30 * base || aimy > sy + tall * unit * stretch + 20 * base)) continue;

			double h = clamp(w * 0.11, 6 * base, 22 * base) * F("lfx_hp_thick");
			if (style == 2) h = max(3 * base, h * 0.4);
			if (anim == 2 && since < 8) sx += sin(since * 130 + e.FracTic * 130) * h * (8 - since) / 8.0;

			double share = clamp(bar.shown / bar.full, 0.0, 1.0);
			double trail = clamp(bar.ghost / bar.full, 0.0, 1.0);
			double alpha = opacity * (a.health > 0 ? 1.0 : clamp(1.0 - since / 35.0, 0.0, 1.0));

			Color shade = Picked("lfx_hp_color");
			if (mode == 0) shade = Color(255, int(255 * clamp(2.0 - share * 2.0, 0.0, 1.0)), int(255 * clamp(share * 2.0, 0.0, 1.0)), 40);
			else if (mode == 2) shade = Rainbow(hue + i * 0.11);
			if (since < 3 && anim != 1) shade = Color(255, 255, 255, 255);

			double textHeight = clamp(w * 0.22, 24 * base, 44 * base) * F("lfx_hp_textsize");
			double numberY = sy - h - textHeight * 0.92;

			if (style == 3)
			{
				// numbers only
				String health = String.Format("%d", max(0, a.health));
				Text(health, sx - TextWidth(health, textHeight) * 0.5, sy - textHeight, textHeight, shade, alpha, mode == 2 ? hue : -1);
				numberY = sy - textHeight * 1.9;
			}
			else
			{
				double left = sx - w * 0.5, ytop = sy - h;
				double edge = F("lfx_hp_border") * base * 2;
				double radius = F("lfx_hp_corner") * h * 0.5, slant = F("lfx_hp_slant") * h;
				if (edge >= 0.5) Shape(left - edge, ytop - edge, w + edge * 2, h + edge * 2, radius > 0 ? radius + edge : 0, slant,
					Picked("lfx_hp_bordercolor"), alpha * 0.9, max(1.0, edge));
				Shape(left, ytop, w, h, radius, slant, Picked("lfx_hp_backcolor"), alpha * F("lfx_hp_back"));
				if ((anim == 0 || anim == 2) && trail > share) Shape(left, ytop, w * trail, h, radius, slant, Picked("lfx_hp_trailcolor"), alpha * 0.75);
				if (mode == 2)
				{
					// the rainbow runs along the bar
					for (int k = 0; k < 16; k++)
					{
						double from = k / 16.0;
						if (from >= share) break;
						Box(left + w * from, ytop, w * min(1.0 / 16.0, share - from) + 1, h, Rainbow(hue + from), alpha);
					}
				}
				else if (share > 0) Shape(left, ytop, w * share, h, radius, slant, shade, alpha);
				if (share > 0 && F("lfx_hp_gloss") > 0)
				{
					Shape(left, ytop, w * share, h * 0.45, radius, slant, Color(255, 255, 255, 255), alpha * F("lfx_hp_gloss") * 0.6);
					Shape(left + radius, ytop + h * 0.7, w * share - radius * 2, h * 0.3, 0, 0, Color(255, 0, 0, 0), alpha * F("lfx_hp_gloss") * 0.45);
				}
				if (style == 1)
				{
					int parts = clamp(I("lfx_hp_segments"), 2, 30);
					for (int k = 1; k < parts; k++) Box(left + w * k / parts - base, ytop, max(1.0, 2 * base), h, Color(255, 0, 0, 0), alpha);
				}
				if (I("lfx_hp_number"))
				{
					String health = String.Format("%d", max(0, a.health));
					int where = I("lfx_hp_numberpos");	// 0 over, 1 inside, 2 right, 3 left
					double size = where == 1 ? max(h * 1.5, textHeight * 0.6) : textHeight;
					double tx = sx - TextWidth(health, size) * 0.5, ty = numberY;
					if (where == 1) ty = ytop + h * 0.5 - size * 0.5;
					else if (where >= 2)
					{
						tx = where == 2 ? left + w + edge + 6 * base : left - edge - 6 * base - TextWidth(health, size);
						ty = ytop + h * 0.5 - size * 0.5;
					}
					Text(health, tx, ty, size, Picked("lfx_hp_numbercolor"), alpha);
					if (where == 0) numberY -= textHeight * 0.85;
				}
			}
			if (I("lfx_hp_name"))
			{
				String tag = a.GetTag();
				Text(tag, sx - TextWidth(tag, textHeight) * 0.5, numberY, textHeight, Picked("lfx_hp_namecolor"), alpha);
			}
		}
	}

	private ui void Picture(LauncherKill kill, bool killer, double cx, double bottom, double room, double alpha, double step)
	{
		int count = killer ? kill.killerCount : kill.victimCount;
		if (count == 0) return;
		int frame = int(step) % count;
		TextureID tex = killer ? kill.killerFrames[frame] : kill.victimFrames[frame];
		// one scale for all the frames, from the first
		TextureID start = killer ? kill.killerFrames[0] : kill.victimFrames[0];
		Vector2 first = TexMan.GetScaledSize(start);
		if (first.x <= 0 || first.y <= 0) return;
		double scale = room / max(first.x, first.y);
		Vector2 size = TexMan.GetScaledSize(tex);
		size *= scale;
		// a frame much bigger than the first (stand-in sprites of some mods) is shrunk to the row
		double over = max(size.x, size.y) / room;
		if (over > 1.0) size /= over;
		double left = cx - size.x * 0.5, top = bottom - size.y;
		if (TexMan.GetName(tex).IndexOf("CSPIC") != 0)
		{
			// Doom sprites: a light rim and more brightness, or they vanish into the dark row
			double r = max(1.0, Screen.GetHeight() / 600.0);
			for (int k = 0; k < 4; k++)
				Screen.DrawTexture(tex, false, left + (k == 0 ? -r : k == 1 ? r : 0), top + (k == 2 ? -r : k == 3 ? r : 0),
					DTA_DestWidthF, size.x, DTA_DestHeightF, size.y, DTA_TopLeft, true, DTA_Alpha, alpha, DTA_FillColor, 0xC8C8C8);
			Screen.DrawTexture(tex, false, left, top, DTA_DestWidthF, size.x, DTA_DestHeightF, size.y, DTA_TopLeft, true, DTA_Alpha, alpha);
			Screen.DrawTexture(tex, false, left, top, DTA_DestWidthF, size.x, DTA_DestHeightF, size.y, DTA_TopLeft, true,
				DTA_Alpha, alpha * 0.7, DTA_LegacyRenderStyle, STYLE_Add);
			return;
		}
		Screen.DrawTexture(tex, false, left, top, DTA_DestWidthF, size.x, DTA_DestHeightF, size.y,
			DTA_TopLeft, true, DTA_Alpha, alpha);
	}

	// what lies behind one line of the feed
	private ui void Panel(double x, double y, double w, double h, double base, bool onRight, bool mine, Color accent, double alpha)
	{
		int style = I("lfx_kf_style");	// 0 soft fade, 1 card, 2 glass, 3 slanted, 4 box, 5 nothing
		double back = alpha * F("lfx_kf_backalpha");
		Color base1 = Picked("lfx_kf_backcolor");
		double radius = style == 3 || style == 4 ? 0 : F("lfx_kf_corner") * h * 0.5;
		double slant = style == 3 ? h * 0.5 : 0;
		double glow = F("lfx_kf_glow");
		if (glow > 0 && style != 5)
		{
			for (int k = 3; k >= 1; k--)
				Shape(x - k * 2 * base, y - k * 2 * base, w + k * 4 * base, h + k * 4 * base, radius + k * 2 * base, slant, accent,
					alpha * glow * 0.09 * (4 - k), 2 * base);
		}
		if (style != 5)
		{
			// solid towards the screen edge the feed hangs on
			Shape(x, y, w, h, radius, slant, base1, back, 0, style == 0 ? (onRight ? 1 : -1) : 0);
			if (mine && F("lfx_kf_tint") > 0)
				Shape(x, y, w, h, radius, slant, accent, alpha * F("lfx_kf_tint"), 0, onRight ? 1 : -1);
			if (style == 2)
			{
				Shape(x, y, w, h * 0.46, radius, slant, Color(255, 255, 255, 255), back * 0.16);
				Shape(x, y, w, h, radius, slant, Color(255, 255, 255, 255), back * 0.3, max(1.0, base));
			}
		}
		double border = F("lfx_kf_border") * base;
		if (border >= 0.5) Shape(x, y, w, h, radius, slant, Picked("lfx_kf_bordercolor"), alpha, max(1.0, border));
		double strip = F("lfx_kf_strip") * base;
		int side = I("lfx_kf_stripside");	// 0 outer end, 1 inner end, 2 under, 3 over
		if (strip >= 0.5)
		{
			bool right = side == 0 ? onRight : !onRight;
			if (side < 2) Shape(right ? x + w - strip - 2 * base : x + 2 * base, y + h * 0.18, strip, h * 0.64, strip * 0.5, slant * 0.64, accent, alpha);
			else Shape(x + radius, side == 2 ? y + h - strip : y, w - radius * 2, strip, strip * 0.5, 0, accent, alpha, 0, onRight ? 1 : -1);
		}
	}

	private ui void DrawFeed(double frac)
	{
		if (kills.Size() == 0) return;
		double base = Screen.GetHeight() / 1080.0 * F("lfx_kf_size");
		double life = F("lfx_kf_time") * 35.0;
		double enter = max(1.0, F("lfx_kf_in") * 35.0), leave = max(1.0, F("lfx_kf_out") * 35.0);
		int corner = I("lfx_kf_pos");
		bool onRight = corner == 0 || corner == 2;
		bool fromBottom = corner >= 2;
		int styleIn = I("lfx_kf_stylein"), styleOut = I("lfx_kf_styleout");
		int rows = clamp(I("lfx_kf_rows"), 1, 8);
		bool sprites = I("lfx_kf_sprites") != 0, icon = I("lfx_kf_skull") != 0, gun = I("lfx_kf_weapon") != 0;
		double margin = F("lfx_kf_margin") * Screen.GetHeight() / 1080.0;
		double offset = F("lfx_kf_offy") * Screen.GetHeight() / 1080.0;
		// the minimap in the same corner: the feed makes room for it
		CVar mapOn = CVar.FindCVar("mm_on"), mapAt = CVar.FindCVar("mm_position");
		if (mapOn && mapAt && mapOn.GetBool() && mapAt.GetInt() == corner && !automapactive)
		{
			CVar mapY = CVar.FindCVar("mm_y"), mapSize = CVar.FindCVar("mm_size");
			double taken = Screen.GetHeight() * ((mapY ? mapY.GetFloat() : 0.02) + (mapSize ? clamp(mapSize.GetFloat(), 0.1, 0.9) : 0.42));
			offset += fromBottom ? max(0.0, taken - Screen.GetHeight() * 0.22) : taken;
		}

		double rowHeight = (sprites ? 66 : 46) * base * F("lfx_kf_height");
		double textHeight = 34 * base * F("lfx_kf_textsize");
		double seconds = (level.maptime + frac) / 35.0;
		double hue = seconds * F("lfx_kf_rgbspeed");
		TextureID skull = TexMan.CheckForTexture("graphics/lfx/skull.png", TexMan.Type_Any);

		int drawn = 0;
		for (int i = 0; i < kills.Size() && drawn < rows; i++)
		{
			let kill = kills[i];
			double age = level.maptime + frac - kill.born;
			if (age >= life + leave || age < 0) continue;

			String right = kill.victim;
			String left = kill.killer;
			String tool = gun && kill.weapon.Length() > 0 ? String.Format("[%s]", kill.weapon) : "";
			String more = kill.streak > 1 && I("lfx_kf_streak") ? String.Format("x%d", kill.streak) : "";

			double gap = 10 * base * F("lfx_kf_pad");
			double picture = sprites ? (rowHeight - 6 * base) * F("lfx_kf_picsize") : 0;
			double iconSize = icon ? 36 * base * F("lfx_kf_skullsize") : 0;
			if (I("lfx_kf_names") == 0) { left = kill.killer.Length() > 0 && !sprites ? left : ""; right = sprites && kill.victimCount > 0 ? "" : right; }
			double width = gap;
			bool killerPic = sprites && kill.killer.Length() > 0 && kill.killerCount > 0;
			width += killerPic ? picture + gap : 0;
			if (left.Length() > 0) width += TextWidth(left, textHeight) + gap;
			if (tool.Length() > 0) width += TextWidth(tool, textHeight * 0.75) + gap;
			width += iconSize + gap;
			width += TextWidth(right, textHeight) + gap + (sprites && kill.victimCount > 0 ? picture + gap : 0);
			if (more.Length() > 0) width += TextWidth(more, textHeight) + gap;

			double x = onRight ? Screen.GetWidth() - margin - width : margin;
			x += F("lfx_kf_offx") * Screen.GetHeight() / 1080.0;
			int place = drawn;
			if (I("lfx_kf_oldfirst")) place = max(0, min(kills.Size(), rows) - 1 - drawn);
			double slot = place * (rowHeight + F("lfx_kf_gap") * base);
			double y = fromBottom ? Screen.GetHeight() * 0.78 - rowHeight - slot - offset : margin + slot + offset;
			drawn++;

			// coming in, then going out
			double alpha = F("lfx_kf_alpha");
			double away = (onRight ? 1 : -1) * (width + margin);
			double t = clamp(age / enter, 0.0, 1.0);
			double ease = 1.0 - (1.0 - t) * (1.0 - t) * (1.0 - t);
			double grow = 1.0;
			if (styleIn == 0) x += away * (1.0 - ease);
			else if (styleIn == 1) x += away * (1.0 - t) * cos(t * 540) * (1.0 - t * 0.3);
			else if (styleIn == 2) alpha *= t;
			else if (styleIn == 3) y += (fromBottom ? 1 : -1) * rowHeight * 2 * (1.0 - ease);
			if (styleIn >= 2) alpha *= ease;
			if (age > life)
			{
				double o = clamp((age - life) / leave, 0.0, 1.0);
				if (styleOut == 0) x += away * o * o;
				else if (styleOut == 1) alpha *= 1.0 - o;
				else if (styleOut == 2) y += (fromBottom ? 1 : -1) * rowHeight * o;
				else x -= away * 0.25 * o;
				if (styleOut != 1) alpha *= 1.0 - o * o;
			}
			if (alpha <= 0.01) continue;

			Color accent = Picked(kill.byPlayer ? "lfx_kf_color" : "lfx_kf_color2");
			bool rainbow = I("lfx_kf_rgb") != 0;
			if (rainbow) accent = Rainbow(hue + i * 0.13);

			Panel(x, y, width, rowHeight, base, onRight, kill.byPlayer, accent, alpha);

			double step = seconds * F("lfx_kf_walk");
			double textY = y + (rowHeight - textHeight) * 0.5;
			double bottom = y + rowHeight - 3 * base;
			double at = x + gap;
			if (killerPic)
			{
				Picture(kill, true, at + picture * 0.5, bottom, picture, alpha, step);
				at += picture + gap;
			}
			if (left.Length() > 0)
			{
				Text(left, at, textY, textHeight, accent, alpha, rainbow ? hue : -1);
				at += TextWidth(left, textHeight) + gap;
			}
			if (tool.Length() > 0)
			{
				Text(tool, at, textY + textHeight * 0.14, textHeight * 0.75, Picked("lfx_kf_toolcolor"), alpha);
				at += TextWidth(tool, textHeight * 0.75) + gap;
			}
			if (icon && skull.IsValid())
			{
				double pop = age < enter + 8 ? 1.0 + 0.5 * max(0.0, 1.0 - abs(age - enter) / 8.0) : 1.0;
				double sz = iconSize * pop;
				Screen.DrawTexture(skull, false, at + (iconSize - sz) * 0.5, y + (rowHeight - sz) * 0.5, DTA_DestWidthF, sz,
					DTA_DestHeightF, sz, DTA_TopLeft, true, DTA_Color, Picked("lfx_kf_skullcolor"), DTA_Alpha, alpha);
			}
			at += iconSize + gap;
			Text(right, at, textY, textHeight, Picked("lfx_kf_victimcolor"), alpha);
			at += TextWidth(right, textHeight) + gap;
			if (sprites && kill.victimCount > 0)
			{
				Picture(kill, false, at + picture * 0.5, bottom, picture, alpha, step);
				at += picture + gap;
			}
			if (more.Length() > 0) Text(more, at, textY, textHeight, Picked("lfx_kf_streakcolor"), alpha, rainbow ? hue : -1);
		}
	}
}
