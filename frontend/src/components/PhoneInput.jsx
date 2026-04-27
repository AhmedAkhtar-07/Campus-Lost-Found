import { useMemo, useRef, useState } from 'react'

const COUNTRIES = [
  { code: 'PK', flag: '🇵🇰', dial: '92',  min: 10, max: 10, sample: '300-1234567', label: 'Pakistan' },
  { code: 'US', flag: '🇺🇸', dial: '1',   min: 10, max: 10, sample: '202-555-0142', label: 'United States' },
  { code: 'GB', flag: '🇬🇧', dial: '44',  min: 10, max: 10, sample: '7400-123456',  label: 'United Kingdom' },
  { code: 'IN', flag: '🇮🇳', dial: '91',  min: 10, max: 10, sample: '98765-43210',  label: 'India' },
  { code: 'AE', flag: '🇦🇪', dial: '971', min: 8,  max: 9,  sample: '50-1234567',   label: 'United Arab Emirates' },
  { code: 'SA', flag: '🇸🇦', dial: '966', min: 8,  max: 9,  sample: '50-123-4567',  label: 'Saudi Arabia' },
  { code: 'CA', flag: '🇨🇦', dial: '1',   min: 10, max: 10, sample: '416-555-0142', label: 'Canada' },
]

const DEFAULT_CODE = 'PK'

function findCountry(code) {
  return COUNTRIES.find((c) => c.code === code) || COUNTRIES[0]
}

function detectFromValue(raw) {
  if (!raw) return { country: findCountry(DEFAULT_CODE), local: '' }
  let digits = raw.replace(/\D/g, '')
  if (raw.startsWith('+') === false && digits.length === 11 && digits.startsWith('0')) {
    return { country: findCountry('PK'), local: digits.slice(1) }
  }
  if (raw.startsWith('+')) digits = raw.slice(1).replace(/\D/g, '')
  const sorted = [...COUNTRIES].sort((a, b) => b.dial.length - a.dial.length)
  for (const c of sorted) {
    if (digits.startsWith(c.dial)) {
      return { country: c, local: digits.slice(c.dial.length) }
    }
  }
  return { country: findCountry(DEFAULT_CODE), local: digits }
}

function maskLocal(digits) {
  if (!digits) return ''
  if (digits.length <= 3) return digits
  return `${digits.slice(0, 3)}-${digits.slice(3)}`
}

export default function PhoneInput({ id, value, onChange, required = true }) {
  const detected = useMemo(() => detectFromValue(value || ''), [value])

  // Country code is the only piece of internal state — so the user can
  // pick a country before typing any digits. Resync if the external value
  // changes (e.g. an edit form's fetched data arrives).
  const [countryCode, setCountryCode] = useState(detected.country.code)
  const lastSeenValue = useRef(value)
  /* eslint-disable react-hooks/refs */
  if (value !== lastSeenValue.current) {
    lastSeenValue.current = value
    if (detected.country.code !== countryCode) setCountryCode(detected.country.code)
  }
  /* eslint-enable react-hooks/refs */

  const country = findCountry(countryCode)
  const local = detected.local

  function emit(nextCountry, nextLocal) {
    if (!nextLocal) {
      onChange('')
      return
    }
    onChange('+' + nextCountry.dial + nextLocal)
  }

  function onCountryChange(e) {
    const next = findCountry(e.target.value)
    setCountryCode(next.code)
    emit(next, local.slice(0, next.max))
  }

  function onDigitsChange(e) {
    const next = e.target.value.replace(/\D/g, '').slice(0, country.max)
    emit(country, next)
  }

  const tooShort = local.length > 0 && local.length < country.min

  return (
    <>
      <div className="phone-input">
        <div className="phone-input__prefix">
          <span className="phone-input__flag" aria-hidden="true">{country.flag}</span>
          <span className="phone-input__cc">+{country.dial}</span>
          <span className="phone-input__caret" aria-hidden="true">▾</span>
          <select
            className="phone-input__select"
            value={country.code}
            onChange={onCountryChange}
            aria-label="Country dial code"
          >
            {COUNTRIES.map((c) => (
              <option key={c.code} value={c.code}>
                {c.flag} {c.label} (+{c.dial})
              </option>
            ))}
          </select>
        </div>
        <input
          id={id}
          type="tel"
          className="input phone-input__field"
          required={required}
          inputMode="numeric"
          maxLength={country.max + 1}
          value={maskLocal(local)}
          onChange={onDigitsChange}
          placeholder={country.sample}
        />
      </div>
      {tooShort && (
        <span className="field-error">
          {country.min - local.length} more digit{country.min - local.length === 1 ? '' : 's'} needed.
        </span>
      )}
    </>
  )
}
