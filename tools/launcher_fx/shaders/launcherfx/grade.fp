void main()
{
	vec2 texel = vec2(1.0) / vec2(textureSize(InputTexture, 0));
	vec3 color = texture(InputTexture, TexCoord).rgb;

	vec3 around = texture(InputTexture, TexCoord + vec2(texel.x, 0.0)).rgb
		+ texture(InputTexture, TexCoord - vec2(texel.x, 0.0)).rgb
		+ texture(InputTexture, TexCoord + vec2(0.0, texel.y)).rgb
		+ texture(InputTexture, TexCoord - vec2(0.0, texel.y)).rgb;
	color += (color * 4.0 - around) * Sharpen * 0.25;

	color *= Exposure;
	color *= vec3(1.0 + Warmth * 0.15, 1.0, 1.0 - Warmth * 0.15);
	color = (color - vec3(0.5)) * Contrast + vec3(0.5);
	float gray = dot(color, vec3(0.2126, 0.7152, 0.0722));
	color = mix(vec3(gray), color, Saturation);

	FragColor = vec4(max(color, vec3(0.0)), 1.0);
}
