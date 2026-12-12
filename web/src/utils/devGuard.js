const BYPASS_KEY = 'kb_devguard_off'
let disabled = sessionStorage.getItem(BYPASS_KEY) === '1'

function blank() {
  document.open()
  document.write('<!DOCTYPE html><html><head><meta charset="utf-8"><title></title></head><body style="margin:0;background:#fff"></body></html>')
  document.close()
}

function onKeyDown(e) {
  if (disabled) return
  if (e.key === 'F12') {
    e.preventDefault()
    blank()
    return
  }
  if (e.ctrlKey && e.shiftKey && ['I', 'i', 'J', 'j', 'C', 'c', 'K', 'k'].includes(e.key)) {
    e.preventDefault()
    blank()
    return
  }
  if (e.ctrlKey && (e.key === 'u' || e.key === 'U')) {
    e.preventDefault()
    blank()
  }
}

function onContextMenu(e) {
  if (disabled) return
  e.preventDefault()
}

export function installDevGuard() {
  document.addEventListener('keydown', onKeyDown, true)
  document.addEventListener('contextmenu', onContextMenu, true)
}

export function isGuardDisabled() {
  return disabled
}
