// One transition for every peer tab, including returning to the analysis tab.
// The DOM update must be synchronous so the browser captures the final view.
export function createTabTransition<T>(initial: T, commit: (next: T) => void) {
  let requested = initial
  let revision = 0
  let active: ViewTransition | undefined
  return {
    change(next: T, animate = true) {
      if (next === requested) return
      requested = next
      const current = ++revision
      active?.skipTransition()
      active = undefined
      let committed = false
      const update = () => {
        if (current !== revision || committed) return
        committed = true
        commit(next)
      }
      if (!animate || document.hidden || !document.startViewTransition ||
          matchMedia('(prefers-reduced-motion: reduce)').matches) {
        update()
        return
      }
      try {
        const transition = document.startViewTransition(update)
        active = transition
        // Skipping an in-flight transition rejects ready but still calls update.
        // The revision guard prevents that old callback from restoring an old tab.
        void transition.ready.catch(() => {})
        void transition.finished.then(() => {
          if (active === transition) active = undefined
        }).catch(() => { update() })
      } catch {
        update()
      }
    },
    cancel() {
      revision++
      active?.skipTransition()
      active = undefined
    },
  }
}
