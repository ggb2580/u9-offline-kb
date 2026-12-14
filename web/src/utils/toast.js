let timer = null

export function scheduleToast(clear, ms = 1500) {
  if (timer) clearTimeout(timer)
  timer = setTimeout(() => {
    clear()
    timer = null
  }, ms)
}
