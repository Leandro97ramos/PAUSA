import { useEffect } from 'react';

export interface KeyboardShortcut {
  key: string;
  altKey?: boolean;
  action: () => void;
}

/**
 * Registra atajos globales de teclado (ej. Alt+V/S/C/T/F/R/G).
 */
export function useKeyboardShortcuts(shortcuts: KeyboardShortcut[]) {
  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (!event.key) return;
      const pressedKey = event.key.toLowerCase();

      for (const shortcut of shortcuts) {
        const matchesAlt = shortcut.altKey ? event.altKey : !event.altKey;
        if (matchesAlt && pressedKey === shortcut.key.toLowerCase()) {
          event.preventDefault();
          shortcut.action();
          return;
        }
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [shortcuts]);
}
