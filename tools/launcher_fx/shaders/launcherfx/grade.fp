// colour grading, in this order: detail, light, colour balance, tone, colour, film look

float Luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

vec3 Tone(float degrees)
{
	vec3 k = clamp(abs(mod(degrees / 60.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0);
	return k - Luma(k);
}

vec3 Aces(vec3 x)
{
	return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

vec3 Filmic(vec3 x)
{
	vec3 v = max(x - 0.004, vec3(0.0));
	vec3 r = (v * (6.2 * v + 0.5)) / (v * (6.2 * v + 1.7) + 0.06);
	return pow(r, vec3(2.2));
}

void main()
{
	vec2 texel = vec2(1.0) / vec2(textureSize(InputTexture, 0));
	vec3 color = texture(InputTexture, TexCoord).rgb;

	// sharpening that holds back where the contrast is already high, so edges get no halo
	if (Sharpen > 0.0)
	{
		vec3 n = texture(InputTexture, TexCoord + vec2(0.0, texel.y)).rgb;
		vec3 s = texture(InputTexture, TexCoord - vec2(0.0, texel.y)).rgb;
		vec3 e = texture(InputTexture, TexCoord + vec2(texel.x, 0.0)).rgb;
		vec3 w = texture(InputTexture, TexCoord - vec2(texel.x, 0.0)).rgb;
		vec3 lo = min(color, min(min(n, s), min(e, w)));
		vec3 hi = max(color, max(max(n, s), max(e, w)));
		vec3 room = sqrt(clamp(min(lo, 1.0 - hi) / max(hi, vec3(0.001)), 0.0, 1.0));
		color = clamp(color + (color * 4.0 - n - s - e - w) * room * Sharpen * 0.25, 0.0, 1.0);
	}

	// clarity: local contrast over a wider area; glow: light spilling from what is bright
	if (Clarity != 0.0 || Bloom > 0.0)
	{
		vec3 blur = vec3(0.0);
		vec3 spill = vec3(0.0);
		for (int i = 0; i < 12; i++)
		{
			float a = float(i) * 2.39996;
			float r = 3.0 + float(i) * 1.6;
			vec3 p = texture(InputTexture, TexCoord + vec2(cos(a), sin(a)) * r * texel).rgb;
			blur += p;
			spill += max(p - vec3(BloomStart), vec3(0.0));
		}
		blur /= 12.0;
		color += (color - blur) * Clarity * 0.6;
		color += spill / 12.0 * Bloom * 2.0;
	}

	color = max(color, vec3(0.0)) * Exposure;
	color *= vec3(1.0 + Warmth * 0.15, 1.0 - Tint * 0.10, 1.0 - Warmth * 0.15);

	// shadows, midtones, highlights
	float light = clamp(Luma(color), 0.0, 1.0);
	color += Shadows * 0.25 * (1.0 - smoothstep(0.0, 0.5, light));
	color += Highlights * 0.25 * smoothstep(0.5, 1.0, light);
	color = pow(max(color, vec3(0.0)), vec3(1.0 / max(Midtones, 0.1)));

	// contrast as an S curve around the middle: blacks and whites are not clipped off
	vec3 c = clamp(color, 0.0, 1.0);
	vec3 curve = c * c * (3.0 - 2.0 * c);
	if (Contrast >= 1.0) color = mix(color, curve, clamp(Contrast - 1.0, 0.0, 1.0));
	else color = mix(vec3(0.5), color, Contrast);

	int mode = int(Tonemap + 0.5);
	if (mode == 1) color = Aces(color * 0.9);
	else if (mode == 2) color = Filmic(color * 0.7);
	else if (mode == 3) color = color * (1.0 + color / 4.0) / (1.0 + color) * 1.5;

	// split toning
	light = clamp(Luma(color), 0.0, 1.0);
	color += Tone(ShadowHue) * ShadowTone * 0.25 * (1.0 - light);
	color += Tone(HighHue) * HighTone * 0.25 * light;

	float gray = Luma(color);
	float chroma = max(color.r, max(color.g, color.b)) - min(color.r, min(color.g, color.b));
	// vibrance lifts the dull colours more than the vivid ones
	color = mix(vec3(gray), color, Saturation * (1.0 + Vibrance * (1.0 - clamp(chroma, 0.0, 1.0))));

	// faded film: blacks never quite black
	color = color * (1.0 - Fade * 0.2) + Fade * 0.12;

	FragColor = vec4(max(color, vec3(0.0)), 1.0);
}
