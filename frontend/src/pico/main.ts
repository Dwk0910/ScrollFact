import './style.css'
import {decode, distance, profile} from './protocol'

interface Pico extends EventTarget {
  sendReport(id:number,data:Uint8Array): Promise<void>
  open(): Promise<void>
  close(): Promise<void>
}
interface WebHid extends EventTarget {
  requestDevice(options: {filters: Record<string, number>[]}): Promise<Pico[]>
}
const hid = (navigator as Navigator & {hid?: WebHid}).hid
const button = document.querySelector<HTMLButtonElement>('#connect')!
const status = document.querySelector<HTMLElement>('#status')!
const reading = document.querySelector<HTMLElement>('#reading')!
const reverse = document.querySelector<HTMLInputElement>('#reverse')!
let disconnect: (() => void) | undefined

async function forward(delta: number, signal: AbortSignal) {
  const [tab] = await chrome.tabs.query({active:true, lastFocusedWindow:true})
  if (!signal.aborted && tab?.id !== undefined && /^https?:/.test(tab.url ?? '')) {
    await chrome.tabs.sendMessage(tab.id, {type:'SF_PICO_TURN', delta}, {frameId:0})
  }
}

async function listen(device: Pico) {
  const controller = new AbortController()
  const {signal} = controller
  let previous: number | undefined
  let ticks = 0
  let syncing = false
  let outputFailed = false
  async function sync() {
    if (syncing || signal.aborted) return
    syncing = true
    try {
      const [tab] = await chrome.tabs.query({active:true,lastFocusedWindow:true})
      const state = tab?.id !== undefined && /^https?:/.test(tab.url ?? '')
        ? await chrome.tabs.sendMessage(tab.id,{type:'SF_PICO_STATE'},{frameId:0}).catch(()=>undefined)
        : undefined
      if (!signal.aborted) await device.sendReport(0,profile(state))
      outputFailed = false
    } catch { outputFailed = true }
    finally { syncing = false }
  }
  let last = performance.now()
  const watchdog = window.setInterval(() => {
    if (performance.now()-last > 2000) {
      previous = undefined
      status.textContent = '입력 신호가 없어요. USB 연결을 확인해 주세요.'
    }
  }, 1000)
  try {
    await new Promise<void>(resolve => {
      disconnect = () => { status.textContent = '연결 해제됨'; resolve() }
      hid?.addEventListener('disconnect', event => {
        if ((event as Event & {device:Pico}).device === device) disconnect?.()
      }, {signal})
      device.addEventListener('inputreport', event => {
        const {data,reportId} = event as Event & {data:DataView;reportId:number}
        const packet = reportId === 0 && decode(data)
        if (!packet) return
        // Input heartbeats keep the motor lease alive even in a background tab.
        if (packet.motor) void sync()
        const now = performance.now()
        const delta = distance(now-last > 2000 ? undefined : previous, packet.position) * (reverse.checked ? -1 : 1)
        previous = packet.position
        last = now
        ticks += delta
        status.textContent = packet.sensor ? '연결됨 · 다이얼 준비 완료' : '연결됨 · GP16 센서 신호 없음'
        reading.textContent = `이동 합계 ${ticks}칸 · 진동 ${!packet.erm?'장치 오류':packet.feedback?'켜짐':'꺼짐'}`
        if (packet.motor) {
          const {engaged,calibrated,steps,emphasis} = packet.motor
          const motor = outputFailed ? '상태 전송 실패' : engaged ? `걸림 ${steps}칸${emphasis?' · 강조':''}` : calibrated ? '자유 회전' : '모터 미보정'
          reading.textContent += ' · ' + motor
        }
        if (delta) void forward(delta,signal).catch(()=>undefined)
      }, {signal})
      status.textContent = '입력 신호 확인 중'
      button.textContent = '연결 해제'
      button.disabled = false
    })
  } finally {
    controller.abort()
    clearInterval(watchdog)
    disconnect = undefined
    reading.textContent = ''
    await device.close().catch(()=>undefined)
  }
}

if (!hid || !globalThis.chrome?.tabs) {
  status.textContent = 'WebHID를 지원하는 브라우저의 ScrollFact 확장에서 열어 주세요.'
  button.disabled = true
} else button.onclick = async () => {
  button.disabled = true
  if (disconnect) { disconnect(); return }
  try {
    const [device] = await hid.requestDevice({filters:[{vendorId:0x239a,productId:0xcafe,usagePage:0xff00,usage:0x53}]})
    if (!device) return
    await navigator.locks.request('scrollfact-pico',{ifAvailable:true},async lock => {
      if (!lock) { status.textContent = '다른 탭에서 이미 연결했어요.'; return }
      await device.open()
      await listen(device)
    })
  } catch {
    status.textContent = '연결을 완료하지 못했어요. 장치를 확인하고 다시 시도하세요.'
  } finally {
    button.textContent = 'Pico 연결'
    button.disabled = false
  }
}
