// The CS 1.6 arsenal: the engine hands out one of these for every weapon model and sets kind,
// reloadtics and the name. 0 knife, 1 pistol, 2 smg, 3 rifle, 4 sniper, 5 mg, 6 shotgun, 7 grenade
class LauncherCSGun : Weapon
{
	int kind;
	int reloadtics;
	int spent;

	Default
	{
		Weapon.Kickback 100;
		+INVENTORY.UNDROPPABLE
		Tag "CS gun";
	}

	clearscope int MagSize() const
	{
		static const int Sizes[] = { 0, 12, 30, 30, 10, 100, 8, 0 };
		return Sizes[clamp(kind, 0, 7)];
	}

	action void A_CSFire()
	{
		let gun = LauncherCSGun(invoker);
		int delay = 3;
		if (gun.MagSize() > 0) gun.spent++;
		switch (gun.kind)
		{
		case 0:
			A_CustomPunch(30, true, CPF_PULLIN, "BulletPuff", 80);
			delay = 16;
			break;
		case 1:
			A_StartSound("weapons/pistol", CHAN_WEAPON);
			A_FireBullets(1.5, 1, 1, 14, "LauncherCSPuff", FBF_NORANDOM);
			delay = 8;
			break;
		case 2:
			A_StartSound("weapons/pistol", CHAN_WEAPON);
			A_FireBullets(3.5, 2.5, -1, 11, "LauncherCSPuff", FBF_NORANDOM);
			delay = 2;
			break;
		case 4:
			A_StartSound("weapons/shotgf", CHAN_WEAPON);
			A_FireBullets(0, 0, 1, 180, "LauncherCSPuff", FBF_NORANDOM);
			delay = 45;
			break;
		case 5:
			A_StartSound("weapons/pistol", CHAN_WEAPON);
			A_FireBullets(4, 3, -1, 15, "LauncherCSPuff", FBF_NORANDOM);
			delay = 2;
			break;
		case 6:
			A_StartSound("weapons/shotgf", CHAN_WEAPON);
			A_FireBullets(6, 4, 9, 8, "LauncherCSPuff", FBF_NORANDOM);
			delay = 28;
			break;
		case 7:
			delay = 1;		// thrown by the Throw states
			break;
		default:
			A_StartSound("weapons/pistol", CHAN_WEAPON);
			A_FireBullets(2.5, 1.8, -1, 17, "LauncherCSPuff", FBF_NORANDOM);
			delay = 3;
			break;
		}
		if (gun.kind >= 1 && gun.kind <= 6) A_CSFlash();
		if (player) player.GetPSprite(PSP_WEAPON).tics = 1;
	}

	// a flash at the muzzle of the model on screen
	action void A_CSFlash()
	{
		if (!CVar.FindCVar("lfx_mf").GetBool()) return;
		if (!CVar.FindCVar("lfx_cam").GetBool()) return;	// first person: the engine draws it on the gun
		Vector3 at; bool have, silent;
		[at, have, silent] = CSMuzzle();
		if (!have || silent) return;
		Vector3 off = level.Vec3Diff(pos, at);
		TextureID tex = TexMan.CheckForTexture("graphics/lfx/muzzle.png", TexMan.Type_Any);
		int col = CVar.FindCVar("lfx_mf_color").GetInt() | 0xff000000;
		double size = CVar.FindCVar("lfx_mf_size").GetFloat() * frandom[csflash](0.8, 1.2);
		if (CVar.FindCVar("lfx_cam").GetBool()) size *= 2;	// seen from further away
		double alpha = CVar.FindCVar("lfx_mf_alpha").GetFloat();
		int life = clamp(CVar.FindCVar("lfx_mf_life").GetInt(), 1, 8);
		A_SpawnParticleEx(col, tex, STYLE_Add, SPF_FULLBRIGHT | SPF_ROLL, life, size, 0,
			off.x, off.y, off.z, vel.x, vel.y, vel.z, 0, 0, 0, alpha, 0, 0, frandom[csflash](0, 360));
	}

	// the wait after a shot, one tic of which the Fire frame has used
	action State A_CSWait()
	{
		static const int Waits[] = { 15, 7, 1, 2, 44, 1, 27, 39 };
		let gun = LauncherCSGun(invoker);
		if (gun.kind == 7) return gun.FindState("Throw");
		if (player) player.GetPSprite(PSP_WEAPON).tics = Waits[clamp(gun.kind, 0, 7)];
		return null;
	}

	action State A_CSCheck()
	{
		let gun = LauncherCSGun(invoker);
		if (gun.MagSize() > 0 && gun.spent >= gun.MagSize()) return gun.FindState("Reload");
		return null;
	}

	action State A_CSReloadStart()
	{
		let gun = LauncherCSGun(invoker);
		if (gun.spent <= 0) return gun.FindState("Ready");
		if (player) player.GetPSprite(PSP_WEAPON).tics = max(1, gun.reloadtics);
		return null;
	}

	action void A_CSReloadDone()
	{
		LauncherCSGun(invoker).spent = 0;
	}

	States
	{
	Spawn:
		TNT1 A -1;
		Stop;
	Ready:
		TNT1 A 1 A_WeaponReady(WRF_ALLOWRELOAD);
		Loop;
	Deselect:
		TNT1 A 1 A_Lower(18);
		Loop;
	Select:
		TNT1 A 1 A_Raise(18);
		Loop;
	Fire:
		TNT1 A 0 A_CSCheck();
		TNT1 A 1 A_CSFire();
		TNT1 A 1 A_CSWait();
		TNT1 A 0 A_ReFire();
		Goto Ready;
	Throw:
		TNT1 A 18;
		TNT1 A 1 A_FireProjectile("LauncherCSNade", 0, false, 4, 6, 0, -6);
		TNT1 A 24;
		TNT1 A 0 A_ReFire();
		Goto Ready;
	Reload:
		TNT1 A 1 A_CSReloadStart();
		TNT1 A 0 A_CSReloadDone();
		Goto Ready;
	}
}
class LauncherCS00 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1000; } }
class LauncherCS01 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1001; } }
class LauncherCS02 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1002; } }
class LauncherCS03 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1003; } }
class LauncherCS04 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1004; } }
class LauncherCS05 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1005; } }
class LauncherCS06 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1006; } }
class LauncherCS07 : LauncherCSGun { Default { Weapon.SlotNumber 1; Weapon.SelectionOrder 1007; } }
class LauncherCS08 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1008; } }
class LauncherCS09 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1009; } }
class LauncherCS10 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1010; } }
class LauncherCS11 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1011; } }
class LauncherCS12 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1012; } }
class LauncherCS13 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1013; } }
class LauncherCS14 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1014; } }
class LauncherCS15 : LauncherCSGun { Default { Weapon.SlotNumber 2; Weapon.SelectionOrder 1015; } }
class LauncherCS16 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1016; } }
class LauncherCS17 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1017; } }
class LauncherCS18 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1018; } }
class LauncherCS19 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1019; } }
class LauncherCS20 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1020; } }
class LauncherCS21 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1021; } }
class LauncherCS22 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1022; } }
class LauncherCS23 : LauncherCSGun { Default { Weapon.SlotNumber 3; Weapon.SelectionOrder 1023; } }
class LauncherCS24 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1024; } }
class LauncherCS25 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1025; } }
class LauncherCS26 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1026; } }
class LauncherCS27 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1027; } }
class LauncherCS28 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1028; } }
class LauncherCS29 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1029; } }
class LauncherCS30 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1030; } }
class LauncherCS31 : LauncherCSGun { Default { Weapon.SlotNumber 4; Weapon.SelectionOrder 1031; } }
class LauncherCS32 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1032; } }
class LauncherCS33 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1033; } }
class LauncherCS34 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1034; } }
class LauncherCS35 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1035; } }
class LauncherCS36 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1036; } }
class LauncherCS37 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1037; } }
class LauncherCS38 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1038; } }
class LauncherCS39 : LauncherCSGun { Default { Weapon.SlotNumber 5; Weapon.SelectionOrder 1039; } }
class LauncherCS40 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1040; } }
class LauncherCS41 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1041; } }
class LauncherCS42 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1042; } }
class LauncherCS43 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1043; } }
class LauncherCS44 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1044; } }
class LauncherCS45 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1045; } }
class LauncherCS46 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1046; } }
class LauncherCS47 : LauncherCSGun { Default { Weapon.SlotNumber 6; Weapon.SelectionOrder 1047; } }
class LauncherCS48 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1048; } }
class LauncherCS49 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1049; } }
class LauncherCS50 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1050; } }
class LauncherCS51 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1051; } }
class LauncherCS52 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1052; } }
class LauncherCS53 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1053; } }
class LauncherCS54 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1054; } }
class LauncherCS55 : LauncherCSGun { Default { Weapon.SlotNumber 7; Weapon.SelectionOrder 1055; } }
class LauncherCS56 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1056; } }
class LauncherCS57 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1057; } }
class LauncherCS58 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1058; } }
class LauncherCS59 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1059; } }
class LauncherCS60 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1060; } }
class LauncherCS61 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1061; } }
class LauncherCS62 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1062; } }
class LauncherCS63 : LauncherCSGun { Default { Weapon.SlotNumber 8; Weapon.SelectionOrder 1063; } }

// The thrown grenade. The engine draws the pack's w_ model on it when there is one.
class LauncherCSNade : Actor
{
	int fuse;

	Default
	{
		Radius 4;
		Height 6;
		Speed 22;
		Damage 0;
		Gravity 0.45;
		Projectile;
		-NOGRAVITY
		+BOUNCEONWALLS
		+BOUNCEONFLOORS
		+CANBOUNCEWATER
		BounceType "Doom";
		BounceFactor 0.45;
		WallBounceFactor 0.45;
		BounceCount 8;
	}

	override void Tick()
	{
		Super.Tick();
		if (!bNoInteraction && !isFrozen() && ++fuse == 60) SetStateLabel("Boom");
	}

	States
	{
	Spawn:
		PLSS A 1 Bright;
		Loop;
	Death:
		PLSS A 1;
		Wait;
	Boom:
		MISL B 6 Bright
		{
			bNoGravity = true;
			bMissile = false;
			Vel = (0, 0, 0);
			A_StartSound("weapons/rocklx", CHAN_BODY);
			A_Explode(160, 160);
		}
		MISL C 5 Bright;
		MISL D 5 Bright;
		Stop;
	}
}

// Marks where a CS bullet ends and draws the streak from the shooter to there.
class LauncherCSPuff : BulletPuff
{
	Default
	{
		+ALWAYSPUFF
		+PUFFONACTORS
		+PUFFGETSOWNER
	}

	override void PostBeginPlay()
	{
		Super.PostBeginPlay();
		if (!target || !target.player || !CVar.FindCVar("lfx_tr").GetBool()) return;
		// from the muzzle of the model; a little right of and below the eyes when none is drawn
		Vector3 from; bool have, silent;
		[from, have, silent] = target.CSMuzzle();
		if (!have)
		{
			from = (target.pos.xy, target.player.viewz - 7);
			from.xy += AngleToVector(target.angle - 90, 5);
		}
		Vector3 way = level.Vec3Diff(from, pos);
		double length = way.Length();
		if (length < 1) return;
		way /= length;
		if (!CVar.FindCVar("lfx_cam").GetBool()) return;	// first person: the engine draws it
		int col = CVar.FindCVar("lfx_tr_color").GetInt();
		double size = CVar.FindCVar("lfx_tr_size").GetFloat();
		double alpha = CVar.FindCVar("lfx_tr_alpha").GetFloat();
		int life = clamp(CVar.FindCVar("lfx_tr_life").GetInt(), 1, 35);
		double gap = max(4.0, CVar.FindCVar("lfx_tr_gap").GetFloat());
		double start = CVar.FindCVar("lfx_tr_start").GetFloat();
		// never more than 80 dots a shot, however far it goes
		gap = max(gap, (length - start) / 80);
		for (double d = start; d < length; d += gap)
		{
			Vector3 at = level.Vec3Diff(pos, level.Vec3Offset(from, way * d));
			A_SpawnParticle(col | 0xff000000, SPF_FULLBRIGHT, life, size * clamp(d / 96, 0.3, 1.0), 0, at.x, at.y, at.z,
				0, 0, 0, 0, 0, 0, alpha, alpha / life);
		}
	}
}
