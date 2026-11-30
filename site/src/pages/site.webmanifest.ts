import { getImage } from 'astro:assets';
import crescent from '../../../desktop/src/main/resources/dev/nishi/desktop/nishi.png';
import { sitePath } from '../deployment.mjs';

export async function GET() {
  const icons = await Promise.all([192, 512].map(async (size) => {
    const image = await getImage({ src: crescent, width: size, height: size, format: 'png' });
    return { src: image.src, sizes: `${size}x${size}`, type: 'image/png', purpose: 'any' };
  }));
  return new Response(JSON.stringify({
    name: 'Nishi',
    short_name: 'Nishi',
    id: sitePath('/'),
    start_url: sitePath('/'),
    scope: sitePath('/'),
    display: 'browser',
    theme_color: '#0b0f19',
    background_color: '#0f1420',
    icons,
  }), { headers: { 'Content-Type': 'application/manifest+json' } });
}
