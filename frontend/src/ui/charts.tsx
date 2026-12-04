// Small SVG charts for the dashboard, drawn with the app's own tokens (no chart library): thin marks with rounded
// data ends, a recessive grid, one y axis, and a hover tooltip on every mark. Text always uses the text inks.
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { cx } from './kit'

/** Width of an element, kept up to date. */
function useWidth<T extends HTMLElement>() {
  const ref = useRef<T>(null)
  const [width, setWidth] = useState(0)
  useEffect(() => {
    const el = ref.current
    if (!el) return
    const observer = new ResizeObserver(([entry]) => setWidth(Math.floor(entry.contentRect.width)))
    observer.observe(el)
    return () => observer.disconnect()
  }, [])
  return [ref, width] as const
}

/** "Nice" round top for an axis and its ticks. */
function niceTicks(max: number, count = 4) {
  if (max <= 0) return { top: 1, ticks: [0] }
  const raw = max / count
  const power = 10 ** Math.floor(Math.log10(raw))
  const step = [1, 2, 2.5, 5, 10].map((m) => m * power).find((s) => s >= raw) ?? raw
  const top = Math.ceil(max / step) * step
  const ticks: number[] = []
  for (let v = 0; v <= top + step / 2; v += step) ticks.push(v)
  return { top, ticks }
}

/** Range of a line that does not start at zero: a little air above and below. */
function paddedRange(values: number[]) {
  const min = Math.min(...values)
  const max = Math.max(...values)
  const pad = (max - min) * 0.15 || max * 0.01 || 1
  return { lo: min - pad, hi: max + pad }
}

function Tooltip({ x, y, width, children }: { x: number; y: number; width: number; children: ReactNode }) {
  const left = Math.min(Math.max(x, 90), Math.max(90, width - 90))
  return (
    <div
      role="status"
      className="pointer-events-none absolute z-10 -translate-x-1/2 -translate-y-full rounded-lg border border-line-strong bg-surface px-3 py-2 text-xs shadow-lg"
      style={{ left, top: Math.max(y, 96) - 8 }}
    >
      {children}
    </div>
  )
}

export function TipRow({ label, value, swatch }: { label: string; value: ReactNode; swatch?: string }) {
  return (
    <div className="flex items-center justify-between gap-4 whitespace-nowrap">
      <span className="flex items-center gap-1.5 text-ink-2">
        {swatch && <span className="size-2 rounded-sm" style={{ background: swatch }} />}
        {label}
      </span>
      <span className="num font-semibold text-ink">{value}</span>
    </div>
  )
}

const AXIS = { top: 12, right: 8, bottom: 26, left: 58 }

/**
 * Vertical bars over time (one series). Labels on the x axis are thinned so they never collide.
 */
export function BarChart<T>({
  data,
  value,
  label,
  axisFormat,
  tooltip,
  height = 240,
  color = 'var(--c-primary)',
  ariaLabel,
}: {
  data: T[]
  value: (d: T) => number
  label: (d: T) => string
  axisFormat: (v: number) => string
  tooltip: (d: T) => ReactNode
  height?: number
  color?: string
  ariaLabel: string
}) {
  const [ref, width] = useWidth<HTMLDivElement>()
  const [hover, setHover] = useState<number | null>(null)
  const plotW = Math.max(0, width - AXIS.left - AXIS.right)
  const plotH = height - AXIS.top - AXIS.bottom
  const { top, ticks } = niceTicks(Math.max(0, ...data.map(value)))
  const slot = data.length ? plotW / data.length : 0
  const barW = Math.max(2, Math.min(36, slot * 0.68))
  const y = (v: number) => AXIS.top + plotH - (v / top) * plotH
  const every = Math.max(1, Math.ceil(data.length / Math.max(1, Math.floor(plotW / 64))))
  // Days with a bar always carry their date, so a lone bar is never read as the neighbour day. Regular dates (and
  // the last day) are kept only where they do not crowd a labelled bar.
  const minGap = Math.ceil(56 / Math.max(1, slot))
  const withBar = data.flatMap((d, i) => (value(d) > 0 ? [i] : []))
  const marked = withBar.length <= 8 ? withBar : []
  const labelled = new Set<number>(marked)
  for (let i = 0; i < data.length; i++) {
    const regular = i === data.length - 1 || (i % every === 0 && data.length - 1 - i >= every)
    if (regular && [...labelled].every((j) => Math.abs(j - i) >= minGap)) labelled.add(i)
  }

  return (
    <div ref={ref} className="relative w-full" onMouseLeave={() => setHover(null)}>
      {width > 0 && (
        <svg width={width} height={height} role="img" aria-label={ariaLabel}>
          {ticks.map((t) => (
            <g key={t}>
              <line x1={AXIS.left} x2={width - AXIS.right} y1={y(t)} y2={y(t)} stroke="var(--c-line)" strokeDasharray={t === 0 ? undefined : '2 4'} />
              <text x={AXIS.left - 8} y={y(t)} dy="0.32em" textAnchor="end" className="num fill-ink-3 text-[10px]">
                {axisFormat(t)}
              </text>
            </g>
          ))}
          {data.map((d, i) => {
            const v = value(d)
            const cx0 = AXIS.left + slot * i + slot / 2
            const h = Math.max(0, AXIS.top + plotH - y(v))
            const r = Math.min(4, barW / 2, h)
            const x0 = cx0 - barW / 2
            const y0 = AXIS.top + plotH - h
            return (
              <g key={i}>
                {hover === i && <rect x={cx0 - slot / 2} y={AXIS.top} width={slot} height={plotH} fill="var(--c-surface-2)" />}
                {h > 0 && (
                  <path
                    d={`M${x0},${y0 + h} V${y0 + r} Q${x0},${y0} ${x0 + r},${y0} H${x0 + barW - r} Q${x0 + barW},${y0} ${x0 + barW},${y0 + r} V${y0 + h} Z`}
                    fill={color}
                    opacity={hover == null || hover === i ? 1 : 0.55}
                  />
                )}
                {labelled.has(i) && (
                  <text
                    x={Math.min(Math.max(cx0, AXIS.left + 20), width - 22)}
                    y={height - 8}
                    textAnchor="middle"
                    className={cx(marked.includes(i) ? 'fill-ink-2 font-semibold' : 'fill-ink-3', 'text-[10px]')}
                  >
                    {label(d)}
                  </text>
                )}
                <rect
                  x={cx0 - slot / 2}
                  y={AXIS.top}
                  width={slot}
                  height={plotH}
                  fill="transparent"
                  onMouseEnter={() => setHover(i)}
                  onFocus={() => setHover(i)}
                  onBlur={() => setHover(null)}
                  tabIndex={0}
                  aria-label={label(d)}
                />
              </g>
            )
          })}
        </svg>
      )}
      {hover != null && data[hover] && (
        <Tooltip x={AXIS.left + slot * hover + slot / 2} y={y(value(data[hover]))} width={width}>
          {tooltip(data[hover])}
        </Tooltip>
      )}
    </div>
  )
}

/** A line over time (one series) with a crosshair. Points without a value are skipped. */
export function LineChart<T>({
  data,
  value,
  label,
  axisFormat,
  tooltip,
  height = 180,
  color = 'var(--c-gold)',
  ariaLabel,
}: {
  data: T[]
  value: (d: T) => number | null | undefined
  label: (d: T) => string
  axisFormat: (v: number) => string
  tooltip: (d: T) => ReactNode
  height?: number
  color?: string
  ariaLabel: string
}) {
  const [ref, width] = useWidth<HTMLDivElement>()
  const [hover, setHover] = useState<number | null>(null)
  const points = data.map((d, i) => ({ d, i, v: value(d) })).filter((p): p is { d: T; i: number; v: number } => p.v != null)
  const plotW = Math.max(0, width - AXIS.left - AXIS.right)
  const plotH = height - AXIS.top - AXIS.bottom
  const { lo, hi } = points.length ? paddedRange(points.map((p) => p.v)) : { lo: 0, hi: 1 }
  const x = (i: number) => AXIS.left + (data.length <= 1 ? plotW / 2 : (i / (data.length - 1)) * plotW)
  const y = (v: number) => AXIS.top + plotH - ((v - lo) / (hi - lo)) * plotH
  const ticks = [lo + (hi - lo) * 0.1, lo + (hi - lo) * 0.5, lo + (hi - lo) * 0.9]
  const path = points.map((p, k) => `${k ? 'L' : 'M'}${x(p.i)},${y(p.v)}`).join(' ')
  const area = points.length > 1 ? `${path} L${x(points.at(-1)!.i)},${AXIS.top + plotH} L${x(points[0].i)},${AXIS.top + plotH} Z` : ''
  const every = Math.max(1, Math.ceil(data.length / Math.max(1, Math.floor(plotW / 64))))
  const hovered = hover == null ? undefined : points.find((p) => p.i === hover)

  const onMove = (e: React.MouseEvent<SVGRectElement>) => {
    const box = e.currentTarget.getBoundingClientRect()
    const rel = (e.clientX - box.left) / Math.max(1, box.width)
    const i = Math.round(rel * (data.length - 1))
    const nearest = points.reduce<number | null>((best, p) => (best == null || Math.abs(p.i - i) < Math.abs(best - i) ? p.i : best), null)
    setHover(nearest)
  }

  return (
    <div ref={ref} className="relative w-full" onMouseLeave={() => setHover(null)}>
      {width > 0 && (
        <svg width={width} height={height} role="img" aria-label={ariaLabel}>
          <defs>
            <linearGradient id="line-fill" x1="0" x2="0" y1="0" y2="1">
              <stop offset="0%" stopColor={color} stopOpacity={0.22} />
              <stop offset="100%" stopColor={color} stopOpacity={0} />
            </linearGradient>
          </defs>
          {ticks.map((t) => (
            <g key={t}>
              <line x1={AXIS.left} x2={width - AXIS.right} y1={y(t)} y2={y(t)} stroke="var(--c-line)" strokeDasharray="2 4" />
              <text x={AXIS.left - 8} y={y(t)} dy="0.32em" textAnchor="end" className="num fill-ink-3 text-[10px]">
                {axisFormat(t)}
              </text>
            </g>
          ))}
          {data.map((d, i) =>
            i % every === 0 ? (
              <text key={i} x={x(i)} y={height - 8} textAnchor="middle" className="fill-ink-3 text-[10px]">
                {label(d)}
              </text>
            ) : null,
          )}
          {area && <path d={area} fill="url(#line-fill)" />}
          <path d={path} fill="none" stroke={color} strokeWidth={2} strokeLinejoin="round" strokeLinecap="round" />
          {points.length === 1 && <circle cx={x(points[0].i)} cy={y(points[0].v)} r={4} fill={color} />}
          {hovered && (
            <>
              <line x1={x(hovered.i)} x2={x(hovered.i)} y1={AXIS.top} y2={AXIS.top + plotH} stroke="var(--c-line-strong)" />
              <circle cx={x(hovered.i)} cy={y(hovered.v)} r={5} fill={color} stroke="var(--c-surface)" strokeWidth={2} />
            </>
          )}
          <rect x={AXIS.left} y={AXIS.top} width={plotW} height={plotH} fill="transparent" onMouseMove={onMove} />
        </svg>
      )}
      {hovered && (
        <Tooltip x={x(hovered.i)} y={y(hovered.v)} width={width}>
          {tooltip(hovered.d)}
        </Tooltip>
      )}
    </div>
  )
}

/** Horizontal bars with the label on the left and the value on the right (one series). */
export function HBars<T>({
  data,
  value,
  label,
  valueLabel,
  detail,
  color = 'var(--c-gold)',
}: {
  data: T[]
  value: (d: T) => number
  label: (d: T) => ReactNode
  valueLabel: (d: T) => ReactNode
  detail?: (d: T) => ReactNode
  color?: string
}) {
  const max = Math.max(1e-9, ...data.map(value))
  return (
    <ul className="flex flex-col gap-3.5">
      {data.map((d, i) => (
        <li key={i}>
          <div className="mb-1.5 flex flex-wrap items-baseline justify-between gap-x-3 gap-y-0.5 text-sm">
            <span className="font-bold text-ink">{label(d)}</span>
            <span className="num text-ink-2">{valueLabel(d)}</span>
          </div>
          <div className="h-2 rounded-full bg-surface-2">
            <div className="h-full rounded-full" style={{ width: `${Math.max(1.5, (value(d) / max) * 100)}%`, background: color }} />
          </div>
          {detail && <div className="mt-1 text-xs text-ink-2">{detail(d)}</div>}
        </li>
      ))}
    </ul>
  )
}

const WEEKDAYS = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom']

/** Purchases by weekday and hour: one hue, darker = more purchases. */
export function Heatmap({
  cells,
  tooltip,
}: {
  cells: { weekday: number; hour: number; count: number }[]
  tooltip: (weekday: number, name: string, hour: number, count: number) => ReactNode
}) {
  const [hover, setHover] = useState<{ w: number; h: number; x: number; y: number } | null>(null)
  const [ref, width] = useWidth<HTMLDivElement>()
  const busy = cells.filter((c) => c.count > 0)
  const first = Math.min(7, ...busy.map((c) => c.hour))
  const last = Math.max(18, ...busy.map((c) => c.hour))
  const hours = Array.from({ length: last - first + 1 }, (_, k) => first + k)
  const max = Math.max(1, ...cells.map((c) => c.count))
  const at = (w: number, h: number) => cells.find((c) => c.weekday === w && c.hour === h)?.count ?? 0
  const labelW = 34
  const gap = 3
  const cell = Math.max(10, Math.min(44, (width - labelW - gap * hours.length) / hours.length))
  const heightPx = 7 * (cell + gap) + 18
  const every = cell < 18 ? 3 : cell < 24 ? 2 : 1

  return (
    <div ref={ref} className="relative w-full" onMouseLeave={() => setHover(null)}>
      {width > 0 && (
        <svg width={width} height={heightPx} role="img" aria-label="Compras por día de la semana y hora">
          {WEEKDAYS.map((name, w) => (
            <g key={name}>
              <text x={0} y={w * (cell + gap) + cell / 2} dy="0.32em" className="fill-ink-3 text-[10px]">
                {name}
              </text>
              {hours.map((h, k) => {
                const count = at(w + 1, h)
                const x0 = labelW + k * (cell + gap)
                const y0 = w * (cell + gap)
                return (
                  <rect
                    key={h}
                    x={x0}
                    y={y0}
                    width={cell}
                    height={cell}
                    rx={3}
                    fill={count ? 'var(--c-primary)' : 'var(--c-surface-2)'}
                    fillOpacity={count ? 0.18 + 0.82 * (count / max) : 1}
                    stroke={hover?.w === w + 1 && hover?.h === h ? 'var(--c-ink)' : 'var(--c-line)'}
                    strokeWidth={hover?.w === w + 1 && hover?.h === h ? 1.5 : 0.5}
                    onMouseEnter={() => setHover({ w: w + 1, h, x: x0 + cell / 2, y: y0 })}
                  />
                )
              })}
            </g>
          ))}
          {hours.map((h, k) =>
            k % every === 0 ? (
              <text key={h} x={labelW + k * (cell + gap) + cell / 2} y={heightPx - 4} textAnchor="middle" className="num fill-ink-3 text-[10px]">
                {h}h
              </text>
            ) : null,
          )}
        </svg>
      )}
      {hover && (
        <Tooltip x={hover.x} y={hover.y} width={width}>
          {tooltip(hover.w, WEEKDAYS[hover.w - 1], hover.h, at(hover.w, hover.h))}
        </Tooltip>
      )}
    </div>
  )
}

/** Change against the previous range: arrow, percent and whether it is good news. */
export function Delta({
  now,
  before,
  className,
  vs,
}: {
  now?: number | null
  before?: number | null
  /** Kept for callers; the change is always shown in a neutral color. */
  goodWhenUp?: boolean
  className?: string
  /** Text after the change, such as "vs. periodo anterior". */
  vs?: string
}) {
  if (now == null || before == null) return null
  const tail = vs ? <span className="font-normal text-ink-3">{vs}</span> : null
  if (before === 0) {
    // Nothing to compare with: say nothing rather than "no data".
    return null
  }
  const change = ((now - before) / Math.abs(before)) * 100
  const flat = Math.abs(change) < 0.5
  // Neutral on purpose: a rise or fall in the price is information, not good or bad news.
  const tone = flat ? 'text-ink-3' : 'text-ink-2'
  return (
    <span className={cx('num inline-flex items-center gap-1 text-xs font-semibold', tone, className)}>
      <span>
        {flat ? '●' : change > 0 ? '▲' : '▼'} {flat ? 'Igual' : `${Math.abs(change).toLocaleString('es-CO', { maximumFractionDigits: 1 })} %`}
      </span>
      {tail}
    </span>
  )
}
