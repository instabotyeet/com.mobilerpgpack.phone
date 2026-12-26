void main()
{
	vec2 size = vec2(textureSize(InputTexture, 0));
	vec2 aspect = vec2(size.x / size.y, 1.0);
	vec2 center = TexCoord * 2.0 - vec2(1.0);
	vec2 scaled = center * aspect;
	// 0 in the middle of the screen, 1 in its corners
	float r2 = dot(scaled, scaled) / dot(aspect, aspect);

	// barrel distortion that keeps the corners in the corners, so no black border shows
	vec2 lens = center * (1.0 + Fisheye * r2) / (1.0 + Fisheye) / Zoom;

	vec2 shift = lens * r2 * Chroma;
	vec3 color;
	color.r = texture(InputTexture, (lens + shift) * 0.5 + vec2(0.5)).r;
	color.g = texture(InputTexture, lens * 0.5 + vec2(0.5)).g;
	color.b = texture(InputTexture, (lens - shift) * 0.5 + vec2(0.5)).b;

	color *= 1.0 - Vignette * smoothstep(0.15, 1.0, r2);

	float noise = fract(sin(dot(TexCoord * size + vec2(fract(InputTime) * 977.0), vec2(12.9898, 78.233))) * 43758.5453);
	color += vec3((noise - 0.5) * Grain);

	FragColor = vec4(color, 1.0);
}
