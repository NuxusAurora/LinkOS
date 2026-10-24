/// <reference types="vite/client" />
import {releaseNotes} from './release-notes.mjs';

// Vite embeds the same documents that Android copies into its APK assets.
export const bundledReleaseNotes = releaseNotes(import.meta.glob<string>(
  '../../docs/releases/*.md', {query: '?raw', import: 'default', eager: true},
));
