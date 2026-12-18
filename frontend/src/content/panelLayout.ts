export const PANEL_MOTION_MS = 300

// Follow the panel's actual rendered position, including a reversed transition.
// Reserving the final width first makes the article jump ahead of the panel.
export function createPanelLayoutSync(readVisibleWidth: () => number, writeOffset: (width: number) => void) {
  let frame: number | undefined
  let revision = 0
  function cancel() {
    revision++
    if (frame !== undefined) cancelAnimationFrame(frame)
    frame = undefined
  }
  return {
    cancel,
    sync(target: number) {
      cancel()
      const current = revision
      const deadline = performance.now() + PANEL_MOTION_MS + 100
      const update = () => {
        if (current !== revision) return
        const visible = Math.max(0, readVisibleWidth())
        if (Math.abs(visible - target) < .25 || performance.now() >= deadline) {
          frame = undefined
          writeOffset(target)
          return
        }
        writeOffset(visible)
        frame = requestAnimationFrame(update)
      }
      update()
    },
  }
}
