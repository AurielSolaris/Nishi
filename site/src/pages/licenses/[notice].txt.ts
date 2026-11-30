import type { APIRoute } from 'astro';
import apache from '../../../../LICENSE?raw';
import lucide from '../../../../desktop/src/main/resources/dev/nishi/desktop/icons/LICENSE-LUCIDE?raw';
import notice from '../../../../NOTICE.md?raw';

import openSans from '@fontsource-variable/open-sans/LICENSE?raw';
import jetBrainsMono from '@fontsource-variable/jetbrains-mono/LICENSE?raw';

const notices = { apache, lucide, notice, 'open-sans': openSans, 'jetbrains-mono': jetBrainsMono };

export function getStaticPaths() {
  return Object.entries(notices).map(([name, contents]) => ({
    params: { notice: name }, props: { contents },
  }));
}

export const GET: APIRoute = ({ props }) => new Response(props.contents);
