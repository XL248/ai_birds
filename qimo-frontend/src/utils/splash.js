import { reactive } from 'vue'

/** 全站开屏状态：每次刷新都会 false→true 触发一次 */
export const splashState = reactive({
  visible: true,
  runId: 0
})

export function playSplash() {
  splashState.runId += 1
  splashState.visible = true
}
