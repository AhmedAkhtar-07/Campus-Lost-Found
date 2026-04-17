import { useEffect, useState } from 'react'
import { useNavigate, useParams, Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import { claimsApi } from '../api/claims'
import { reportsApi } from '../api/reports'

export default function ClaimNew() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [questions, setQuestions] = useState([])
  const [answers, setAnswers] = useState([])
  const [report, setReport] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    Promise.all([claimsApi.questions(id), reportsApi.get(id)])
      .then(([qs, detail]) => {
        setQuestions(qs)
        setAnswers(qs.map(() => ''))
        setReport(detail.report)
      })
      .catch((e) => setError(e.response?.data?.message || 'Could not load claim form.'))
      .finally(() => setLoading(false))
  }, [id])

  function setAnswer(i, v) {
    setAnswers((a) => a.map((x, idx) => (idx === i ? v : x)))
  }

  async function onSubmit(e) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      const claim = await claimsApi.submit(id, answers.map((s) => s.trim()))
      navigate(`/claims/${claim.id}`, { replace: true })
    } catch (err) {
      setError(err.response?.data?.message || 'Could not submit claim.')
    } finally {
      setSubmitting(false)
    }
  }

  if (loading) return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>

  if (error && !questions.length) {
    return (
      <div className="page">
        <TopNav />
        <main className="container">
          <div className="stack">
            <Link to={`/reports/${id}`} className="back-link">← Back</Link>
            <div className="alert">{error}</div>
          </div>
        </main>
      </div>
    )
  }

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to={`/reports/${id}`} className="back-link">← Back to report</Link>

          <div className="stack-sm">
            <span className="eyebrow">Claim</span>
            <h1 className="display">
              Claim <span className="italic-fancy">"{report?.title}"</span>
            </h1>
            <p className="muted">
              Answer the finder's verification questions. Your answers are private and shared only with the finder.
            </p>
          </div>

          <form onSubmit={onSubmit} className="form-card">
            <div className="stack">
              {questions.map((q, i) => (
                <div key={i} className="field">
                  <label htmlFor={`q${i}`}>{i + 1}. {q}</label>
                  <input
                    id={`q${i}`}
                    className="input"
                    required
                    maxLength={1000}
                    value={answers[i]}
                    onChange={(e) => setAnswer(i, e.target.value)}
                  />
                </div>
              ))}

              {error && <div className="alert" role="alert">{error}</div>}

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 'var(--s-3)' }}>
                <button type="button" className="btn btn--ghost" onClick={() => navigate(-1)}>
                  Cancel
                </button>
                <button type="submit" className="btn btn--pill" disabled={submitting}>
                  {submitting ? 'Submitting…' : 'Submit claim'}
                </button>
              </div>
            </div>
          </form>
        </div>
      </main>
    </div>
  )
}
