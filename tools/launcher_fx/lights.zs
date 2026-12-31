// Auto lights: the game puts real dynamic lights at the lamps, screens and glowing liquids a map only paints.
// They are ordinary dynamic lights, so PBR materials and the gloss react to them.
class LauncherLamp : Actor
{
	Sector home;
	int homeLight;	// what the sector had when the lamp was made, to follow flickering and switched off rooms
	color shade;
	double reach;
	int shown;		// radius of the light now attached, 0 = none

	Default
	{
		+NOBLOCKMAP
		+NOGRAVITY
		+NOINTERACTION
		+DONTSPLASH
	}

	void Light(int radius, color tint)
	{
		if (radius == shown) return;
		shown = radius;
		if (radius > 0) A_AttachLight("lfxlamp", DynamicLight.PointLight, tint, radius, 0, DYNAMICLIGHT.LF_ATTENUATE);
		else A_RemoveLight("lfxlamp");
	}

	States
	{
	Spawn:
		TNT1 A -1;
		Stop;
	}
}

class LauncherLightsHandler : StaticEventHandler
{
	Array<LauncherLamp> lamps;
	Array<double> far;
	bool built;
	String made;	// the settings the lamps were made with

	private static double Number(String name) { let v = CVar.FindCVar(name); return v ? v.GetFloat() : 0; }
	private static bool Yes(String name) { let v = CVar.FindCVar(name); return v && v.GetBool(); }
	private static String Text(String name) { let v = CVar.FindCVar(name); return v ? v.GetString() : ""; }

	override void WorldLoaded(WorldEvent e)
	{
		lamps.Clear();
		built = false;
		// lamps kept in a saved game are made again
		let it = ThinkerIterator.Create("LauncherLamp");
		Actor old;
		while (old = Actor(it.Next())) old.Destroy();
	}

	override void WorldTick()
	{
		if (!Yes("lfx_al"))
		{
			if (built) Remove();
			return;
		}
		if (level.maptime % 6 != 0) return;
		String wanted = String.Format("%d %d %d %d %d %s", Yes("lfx_al_planes"), Yes("lfx_al_walls"), Yes("lfx_al_liquids"),
			Yes("lfx_al_rooms"), int(Number("lfx_al_spacing")), Text("lfx_al_names"));
		if (!built || wanted != made)
		{
			Remove();
			Build();
			built = true;
			made = wanted;
			Console.Printf("Auto lights: %d lamps in this map", lamps.Size());
		}
		Update();
	}

	private void Remove()
	{
		for (int i = 0; i < lamps.Size(); i++) if (lamps[i]) lamps[i].Destroy();
		lamps.Clear();
		built = false;
	}

	// only the nearest lamps shine, which keeps a big map playable
	private void Update()
	{
		let mo = players[consoleplayer].mo;
		if (!mo) return;
		double range = Number("lfx_al_range");
		int most = int(Number("lfx_al_max"));
		far.Clear();
		for (int i = 0; i < lamps.Size(); i++) far.Push(lamps[i] ? lamps[i].Distance2D(mo) : 1e9);
		// shrink the range until no more than the limit are inside it
		double low = 0, high = range;
		for (int step = 0; step < 12; step++)
		{
			int inside = 0;
			for (int i = 0; i < far.Size(); i++) if (far[i] <= high) inside++;
			if (inside <= most && step == 0) break;
			double middle = (low + high) * 0.5;
			inside = 0;
			for (int i = 0; i < far.Size(); i++) if (far[i] <= middle) inside++;
			if (inside > most) high = middle;
			else low = middle;
		}
		int total = 0;
		for (int i = 0; i < far.Size(); i++) if (far[i] <= high) total++;
		if (total > most) high = low;

		bool unseen = Yes("lfx_al_sight");
		double size = Number("lfx_al_size"), bright = Number("lfx_al_bright");
		for (int i = 0; i < lamps.Size(); i++)
		{
			let lamp = lamps[i];
			if (!lamp) continue;
			if (far[i] > high) { lamp.Light(0, 0); continue; }
			// a lamp behind walls, too far to spill round the corner, costs speed and shows nothing
			if (unseen && far[i] > size * lamp.reach * 2 && !mo.CheckSight(lamp, SF_IGNOREVISIBILITY)) { lamp.Light(0, 0); continue; }
			double on = lamp.homeLight > 0 ? clamp(double(lamp.home.lightlevel) / lamp.homeLight, 0.2, 1.2) : 1.0;
			// the brightness is part of the radius step so that a change of it is seen too
			int radius = max(8, int(size * lamp.reach * on));
			color c = lamp.shade;
			color tint = color(255, int(min(255, c.r * bright)), int(min(255, c.g * bright)), int(min(255, c.b * bright)));
			if (lamp.shown > 0 && bright != shownBright) lamp.Light(0, 0);
			lamp.Light(radius, tint);
		}
		shownBright = bright;
	}
	double shownBright;

	// 0 nothing, 1 lamp, 2 screen, 3 nukage, 4 lava and fire, 5 blood
	private int Kind(String name)
	{
		if (name.Length() == 0) return 0;
		String list = String.Format(" %s ", Text("lfx_al_names"));
		list.ToUpper();
		if (list.IndexOf(String.Format(" %s ", name)) >= 0) return 1;
		if (Yes("lfx_al_liquids"))
		{
			if (name.Left(6) == "NUKAGE" || name.Left(5) == "SLIME" && name.Length() == 7 || name.Left(5) == "SFALL") return 3;
			if (name.Left(4) == "LAVA" || name.Left(7) == "FIRELAV" || name.Left(7) == "FIREMAG" || name.Left(7) == "FIREBLU"
				|| name.Left(7) == "FIREWAL") return 4;
			if (name.Left(5) == "BLOOD" || name.Left(5) == "BFALL") return 5;
		}
		if (name.Left(4) == "LITE" || name.Left(5) == "TLITE" || name.Left(7) == "GRNLITE" || name.IndexOf("LIGHT") >= 0
			|| name.IndexOf("LAMP") >= 0 || name == "CEIL1_2" || name == "CEIL1_3" || name == "CEIL3_4" || name == "FLAT2"
			|| name == "FLAT17" || name == "FLAT22" || name == "FLOOR1_7" || name == "EXITSIGN") return 1;
		if (name.Left(4) == "COMP" && name.Left(7) != "COMPSTA" && name.Left(7) != "COMPTAL") return 2;
		return 0;
	}

	private void Add(Vector3 at, Sector sec, int kind, TextureID tex)
	{
		if (lamps.Size() >= 1500) return;
		let lamp = LauncherLamp(Actor.Spawn("LauncherLamp", at, NO_REPLACE));
		if (!lamp) return;
		color c = tex.IsValid() ? TexMan.GetGlowColor(tex) : color(255, 255, 240);
		double reach = 1.0;
		if (kind == 3) { c = color(255, 75, 190, 55); reach = 0.7; }
		else if (kind == 4) { c = color(255, 255, 125, 35); reach = 0.9; }
		else if (kind == 5) { c = color(255, 200, 35, 25); reach = 0.6; }
		else
		{
			if (!c.r && !c.g && !c.b) c = color(255, 255, 240);
			// a lamp is a little whiter than its picture
			c = color(255, (c.r * 3 + 255) / 4, (c.g * 3 + 255) / 4, (c.b * 3 + 240) / 4);
			if (kind == 2) reach = 0.55;
		}
		lamp.shade = c;
		lamp.reach = reach;
		lamp.home = sec;
		lamp.homeLight = sec.lightlevel;
		lamps.Push(lamp);
	}

	private void Flat(Sector sec, int plane, int kind, TextureID tex)
	{
		if (sec.lines.Size() == 0) return;
		Vector2 low = sec.lines[0].v1.p, high = low;
		for (int i = 0; i < sec.lines.Size(); i++)
		{
			Line l = sec.lines[i];
			low = (min(low.x, min(l.v1.p.x, l.v2.p.x)), min(low.y, min(l.v1.p.y, l.v2.p.y)));
			high = (max(high.x, max(l.v1.p.x, l.v2.p.x)), max(high.y, max(l.v1.p.y, l.v2.p.y)));
		}
		double spacing = max(64.0, Number("lfx_al_spacing"));
		if (kind >= 3) spacing *= 1.5;	// pools are wide, and many lamps over one add up to a flood of colour
		int across = clamp(int((high.x - low.x) / spacing + 0.5), 1, 24);
		int down = clamp(int((high.y - low.y) / spacing + 0.5), 1, 24);
		bool any = false;
		for (int x = 0; x < across; x++) for (int y = 0; y < down; y++)
		{
			Vector2 p = (low.x + (high.x - low.x) * (x + 0.5) / across, low.y + (high.y - low.y) * (y + 0.5) / down);
			if (level.PointInSector(p) != sec) continue;
			Add((p, Height(sec, plane, p)), sec, kind, tex);
			any = true;
		}
		if (!any) Add((sec.centerspot, Height(sec, plane, sec.centerspot)), sec, kind, tex);
	}

	private double Height(Sector sec, int plane, Vector2 p)
	{
		double top = sec.ceilingplane.ZatPoint(p), bottom = sec.floorplane.ZatPoint(p);
		return plane == Sector.ceiling ? max(bottom, top - 16) : min(top, bottom + 20);
	}

	private void Walls()
	{
		double spacing = max(64.0, Number("lfx_al_spacing"));
		for (int i = 0; i < level.Lines.Size(); i++)
		{
			Line l = level.Lines[i];
			for (int s = 0; s < 2; s++)
			{
				Side side = l.sidedef[s];
				if (!side) continue;
				Sector sec = s == 0 ? l.frontsector : l.backsector;
				Sector other = s == 0 ? l.backsector : l.frontsector;
				Vector2 mid = (l.v1.p + l.v2.p) * 0.5;
				double floor = sec.floorplane.ZatPoint(mid), ceil = sec.ceilingplane.ZatPoint(mid);
				for (int part = 0; part < 3; part++)
				{
					double z;
					if (part == Side.mid)
					{
						if (other) continue;
						z = (floor + ceil) * 0.5;
					}
					else
					{
						if (!other) continue;
						if (part == Side.top)
						{
							double under = other.ceilingplane.ZatPoint(mid);
							if (ceil - under < 4) continue;
							z = (max(under, floor) + ceil) * 0.5;
						}
						else
						{
							double over = other.floorplane.ZatPoint(mid);
							if (over - floor < 4) continue;
							z = (floor + min(over, ceil)) * 0.5;
						}
					}
					TextureID tex = side.GetTexture(part);
					if (!tex.IsValid()) continue;
					int kind = Kind(TexMan.GetName(tex).MakeUpper());
					if (!kind) continue;
					Vector2 along = l.delta;
					double length = along.Length();
					if (length < 1) continue;
					Vector2 out_ = (along.y, -along.x) / length;
					if (s == 1) out_ = -out_;
					int count = clamp(int(length / spacing + 0.5), 1, 16);
					for (int n = 0; n < count; n++)
					{
						Vector2 p = l.v1.p + along * ((n + 0.5) / count) + out_ * 14;
						Add((p, z), sec, kind, tex);
					}
				}
			}
		}
	}

	private void Build()
	{
		bool planes = Yes("lfx_al_planes"), rooms = Yes("lfx_al_rooms");
		for (int i = 0; i < level.Sectors.Size(); i++)
		{
			Sector sec = level.Sectors[i];
			bool lit = false;
			for (int plane = Sector.floor; plane <= Sector.ceiling; plane++)
			{
				TextureID tex = sec.GetTexture(plane);
				if (!tex.IsValid() || tex == skyflatnum) continue;
				int kind = Kind(TexMan.GetName(tex).MakeUpper());
				if (!kind || !planes && (kind == 1 || kind == 2)) continue;
				Flat(sec, plane, kind, tex);
				lit = true;
			}
			// a room brighter than all around it has a lamp of some sort
			if (!rooms || lit || sec.lightlevel < 160 || sec.lines.Size() == 0) continue;
			bool brightest = true;
			for (int j = 0; j < sec.lines.Size(); j++)
			{
				Line l = sec.lines[j];
				Sector other = l.frontsector == sec ? l.backsector : l.frontsector;
				if (other && other != sec && other.lightlevel > sec.lightlevel - 24) { brightest = false; break; }
			}
			if (brightest) Add((sec.centerspot, Height(sec, Sector.ceiling, sec.centerspot)), sec, 1, sec.GetTexture(Sector.ceiling));
		}
		if (Yes("lfx_al_walls")) Walls();
	}

	// put what the player is looking at on the list of lamps
	override void NetworkProcess(ConsoleEvent e)
	{
		if (!(e.Name ~== "lfx_al_add")) return;
		let mo = players[e.Player].mo;
		if (!mo) return;
		FLineTraceData hit;
		if (!mo.LineTrace(mo.angle, 4096, mo.pitch, TRF_THRUACTORS, players[e.Player].viewz - mo.pos.z, data: hit)) return;
		if (!hit.HitTexture.IsValid()) return;
		String name = TexMan.GetName(hit.HitTexture).MakeUpper();
		let list = CVar.FindCVar("lfx_al_names");
		String all = list.GetString();
		if (String.Format(" %s ", all).IndexOf(String.Format(" %s ", name)) >= 0 || all.Length() > 200) return;
		list.SetString(all.Length() > 0 ? String.Format("%s %s", all, name) : name);
		Console.Printf("Auto lights: %s is a lamp now", name);
	}
}
