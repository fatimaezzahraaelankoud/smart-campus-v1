import { useState } from 'react'
import {
  Link,
  Navigate,
  NavLink,
  Outlet,
  Route,
  Routes,
  useNavigate,
} from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError, apiRequest } from './api/client'
import { AuthProvider } from './auth/AuthContext'
import { useAuth } from './auth/useAuth'
import type { CampusUser } from './auth/context'
import { AdminCampusPage, AdminUsersPage, EventCreateForm, NotificationsPage, ReservationsPage, TimetablePage } from './RolePages'
import './App.css'

interface CampusEvent {
  id: string
  title: string
  description: string
  location: string
  startsAt: string
  endsAt: string
  capacity: number
  status: 'DRAFT' | 'PUBLISHED' | 'CANCELLED' | string
}

interface EventPage {
  content: CampusEvent[]
  totalElements: number
  loadedAt?: number
}

interface ApiPage<T> {
  content: T[]
  totalElements: number
}

interface DashboardSession {
  id: string
  courseCode: string
  courseTitle: string
  startsAt: string
  endsAt: string
  roomId: string | null
}

interface DashboardGrade {
  id: string
  courseCode: string
  courseTitle: string
  score: number
}

interface DashboardReservation {
  id: string
  purpose: string
  startsAt: string
  status: string
}

interface DashboardCourse {
  id: string
  teacherId: string
}

function App() {
  return (
    <AuthProvider>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<RequireAuth />}>
          <Route element={<CampusLayout />}>
            <Route index element={<DashboardPage />} />
            <Route path="events" element={<EventsPage />} />
            <Route path="profile" element={<ProfilePage />} />
            <Route path="timetable" element={<TimetablePage />} />
            <Route path="reservations" element={<ReservationsPage />} />
            <Route path="notifications" element={<NotificationsPage />} />
            <Route element={<RequireRole roles={['ADMIN']} />}>
              <Route path="admin/users" element={<AdminUsersPage />} />
              <Route path="admin/campus" element={<AdminCampusPage />} />
            </Route>
          </Route>
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AuthProvider>
  )
}

function RequireAuth() {
  const { user, isLoading } = useAuth()
  if (isLoading) return <LoadingScreen />
  return user ? <Outlet /> : <Navigate to="/login" replace />
}

function RequireRole({ roles }: { roles: CampusUser['role'][] }) {
  const { user } = useAuth()
  return user && roles.includes(user.role) ? <Outlet /> : <Navigate to="/" replace />
}

function LoginPage() {
  const { user, signIn, signUp } = useAuth()
  const navigate = useNavigate()
  const [isRegistering, setIsRegistering] = useState(false)
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)

  if (user) return <Navigate to="/" replace />

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setIsSubmitting(true)
    try {
      if (isRegistering) {
        await signUp(fullName.trim(), email.trim(), password)
      } else {
        await signIn(email.trim(), password)
      }
      navigate('/', { replace: true })
    } catch (requestError) {
      setError(
        requestError instanceof ApiError
          ? requestError.message
          : 'Une erreur est survenue. Vérifiez votre connexion puis réessayez.',
      )
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-intro">
        <Link className="brand brand-light" to="/">
          <span className="brand-mark" aria-hidden="true">SC</span>
          <span>smart<span className="brand-accent">campus</span></span>
        </Link>
        <div className="auth-copy">
          <span className="eyebrow eyebrow-light">VOTRE CAMPUS, CONNECTÉ</span>
          <h1>La vie du campus<br />à portée de main.</h1>
          <p>Un seul espace pour vos événements, vos informations et tout ce qui fait vivre votre campus.</p>
        </div>
        <div className="auth-decoration" aria-hidden="true">
          <div className="decoration-orbit orbit-one" />
          <div className="decoration-orbit orbit-two" />
          <div className="decoration-card"><span>✦</span><strong>La communauté</strong><small>commence ici</small></div>
        </div>
        <p className="auth-footer">© 2026 ENSA Safi · Smart Campus</p>
      </section>

      <section className="auth-form-side">
        <div className="auth-form-wrap">
          <span className="eyebrow">{isRegistering ? 'REJOIGNEZ-NOUS' : 'HEUREUX DE VOUS REVOIR'}</span>
          <h2>{isRegistering ? 'Créer un compte' : 'Connectez-vous'}</h2>
          <p className="form-subtitle">
            {isRegistering
              ? 'Créez votre espace étudiant en quelques instants.'
              : 'Accédez à votre espace Smart Campus.'}
          </p>

          <form className="auth-form" onSubmit={handleSubmit}>
            {isRegistering && (
              <label className="field">
                <span>Nom complet</span>
                <input
                  autoComplete="name"
                  value={fullName}
                  onChange={(event) => setFullName(event.target.value)}
                  placeholder="Ex. Amine El Mansouri"
                  minLength={2}
                  maxLength={120}
                  required
                />
              </label>
            )}
            <label className="field">
              <span>Adresse e-mail</span>
              <input
                type="email"
                autoComplete="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="vous@universite.ma"
                required
              />
            </label>
            <label className="field">
              <span>Mot de passe</span>
              <input
                type="password"
                autoComplete={isRegistering ? 'new-password' : 'current-password'}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                placeholder={isRegistering ? 'Au moins 12 caractères' : 'Votre mot de passe'}
                minLength={isRegistering ? 12 : undefined}
                required
              />
            </label>
            {error && <p className="form-error" role="alert">{error}</p>}
            <button className="button button-primary button-wide" disabled={isSubmitting}>
              {isSubmitting ? 'Veuillez patienter…' : isRegistering ? 'Créer mon compte' : 'Se connecter'}
              {!isSubmitting && <span aria-hidden="true">→</span>}
            </button>
          </form>

          <p className="auth-switch">
            {isRegistering ? 'Vous avez déjà un compte ?' : 'Vous n’avez pas encore de compte ?'}{' '}
            <button
              type="button"
              className="text-button"
              onClick={() => {
                setError('')
                setIsRegistering((current) => !current)
              }}
            >
              {isRegistering ? 'Se connecter' : 'Créer un compte étudiant'}
            </button>
          </p>
          <div className="auth-note"><span aria-hidden="true">✦</span>
            {isRegistering
              ? 'L’inscription publique crée un compte étudiant. Les comptes enseignant et administrateur sont attribués par l’administration.'
              : 'Un espace pensé pour toute la communauté universitaire.'}
          </div>
        </div>
      </section>
    </main>
  )
}

function CampusLayout() {
  const { user, signOut } = useAuth()
  const navigate = useNavigate()
  const [logoutError, setLogoutError] = useState('')
  const initials = user?.fullName
    .split(/\s+/)
    .map((part) => part[0])
    .join('')
    .slice(0, 2)
    .toUpperCase()

  async function handleSignOut() {
    setLogoutError('')
    try {
      await signOut()
      navigate('/login', { replace: true })
    } catch {
      setLogoutError('La session locale a été fermée, mais la déconnexion serveur a échoué.')
      navigate('/login', { replace: true })
    }
  }

  return (
    <div className="campus-app">
      <aside className="sidebar">
        <Link className="brand" to="/" aria-label="Smart Campus, accueil">
          <span className="brand-mark" aria-hidden="true">SC</span>
          <span>smart<span className="brand-accent">campus</span></span>
        </Link>
        <div className="sidebar-label">ESPACE CAMPUS</div>
        <nav className="main-nav" aria-label="Navigation principale">
          <NavLink to="/" end className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
            <NavIcon name="home" /> <span>Vue d’ensemble</span>
          </NavLink>
          <NavLink to="/events" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
            <NavIcon name="calendar" /> <span>Événements</span>
          </NavLink>
          <NavLink to="/timetable" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
            <NavIcon name="calendar" /> <span>Cours & horaires</span>
          </NavLink>
          <NavLink to="/profile" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
            <NavIcon name="user" /> <span>Mon profil</span>
          </NavLink>
          <NavLink to="/reservations" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
            <NavIcon name="calendar" /> <span>Salles & réservations</span>
          </NavLink>
          <NavLink to="/notifications" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
            <NavIcon name="user" /> <span>Notifications</span>
          </NavLink>
          {user?.role === 'ADMIN' && (
            <>
              <NavLink to="/admin/users" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
                <NavIcon name="user" /> <span>Gestion des comptes</span>
              </NavLink>
              <NavLink to="/admin/campus" className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
                <NavIcon name="calendar" /> <span>Filières & salles</span>
              </NavLink>
            </>
          )}
        </nav>
        <div className="sidebar-bottom">
          <div className="help-card">
            <span className="help-spark" aria-hidden="true">✦</span>
            <strong>Un campus plus proche</strong>
            <p>Retrouvez toute la vie étudiante au même endroit.</p>
          </div>
          <button type="button" className="nav-link signout-link" onClick={handleSignOut}>
            <NavIcon name="logout" /> <span>Se déconnecter</span>
          </button>
          {logoutError && <p className="sidebar-error" role="status">{logoutError}</p>}
        </div>
      </aside>

      <div className="main-column">
        <header className="topbar">
          <div className="breadcrumb"><span>Mon espace</span><span className="crumb-separator">/</span><strong>Smart Campus</strong></div>
          <div className="topbar-user">
            <div className="topbar-user-copy"><strong>{user?.fullName}</strong><span>{roleLabel(user?.role)}</span></div>
            <Link to="/profile" className="avatar" aria-label="Consulter mon profil">{initials || 'SC'}</Link>
          </div>
        </header>
        <main className="page-content"><Outlet /></main>
        <footer className="page-footer"><span>Smart Campus</span><span>Votre campus, en mouvement.</span></footer>
      </div>
    </div>
  )
}

function DashboardPage() {
  const { user } = useAuth()
  const { data, isLoading, isError } = useEvents()
  const isStudent = user?.role === 'ETUDIANT'
  const isTeacher = user?.role === 'ENSEIGNANT'
  const isAdmin = user?.role === 'ADMIN'
  const scheduleQuery = useQuery({
    queryKey: ['dashboard-timetable', user?.id],
    queryFn: () => apiRequest<DashboardSession[]>(`/timetable?from=${encodeURIComponent(new Date().toISOString())}`),
    enabled: Boolean(user),
  })
  const gradesQuery = useQuery({
    queryKey: ['dashboard-grades', user?.id],
    queryFn: () => apiRequest<DashboardGrade[]>('/grades/me'),
    enabled: isStudent,
  })
  const reservationsQuery = useQuery({
    queryKey: ['dashboard-reservations', user?.id, user?.role],
    queryFn: async () => {
      const loadedAt = Date.now()
      if (isAdmin) {
        const page = await apiRequest<ApiPage<DashboardReservation>>('/reservations/admin?page=0&size=100')
        return { items: page.content, loadedAt }
      }
      return { items: await apiRequest<DashboardReservation[]>('/reservations/me'), loadedAt }
    },
    enabled: Boolean(user),
  })
  const coursesQuery = useQuery({
    queryKey: ['dashboard-courses', user?.id],
    queryFn: () => apiRequest<ApiPage<DashboardCourse>>('/courses?page=0&size=100'),
    enabled: isTeacher,
  })
  const usersQuery = useQuery({
    queryKey: ['dashboard-users'],
    queryFn: () => apiRequest<ApiPage<CampusUser>>('/users/admin?page=0&size=1'),
    enabled: isAdmin,
  })
  const events = data?.content ?? []
  const loadedAt = data?.loadedAt ?? 0
  const upcoming = events
    .filter((event) => event.status === 'PUBLISHED' && Date.parse(event.startsAt) >= loadedAt)
    .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt))
  const nextEvent = upcoming[0]
  const nextSession = (scheduleQuery.data ?? [])
    .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt))[0]
  const reservations = reservationsQuery.data?.items ?? []
  const reservationReferenceTime = reservationsQuery.data?.loadedAt ?? 0
  const futureReservations = reservations.filter((reservation) =>
    ['REQUESTED', 'APPROVED', 'CONFIRMED', 'PENDING'].includes(reservation.status)
      && Date.parse(reservation.startsAt) >= reservationReferenceTime)
  const teacherCourseCount = (coursesQuery.data?.content ?? [])
    .filter((course) => course.teacherId === user?.id).length
  const pendingReservations = reservations.filter((reservation) =>
    ['REQUESTED', 'PENDING'].includes(reservation.status)).length
  const draftEvents = events.filter((event) => event.status === 'DRAFT').length
  const roleCards = isStudent ? [
    {
      label: 'Prochaine séance',
      value: scheduleQuery.isLoading ? '…' : scheduleQuery.isError ? '—' : nextSession ? formatDateTime(nextSession.startsAt) : 'Aucune',
      detail: nextSession ? `${nextSession.courseCode} · ${nextSession.courseTitle}` : 'Votre emploi du temps',
      href: '/timetable',
    },
    {
      label: 'Résultats publiés',
      value: gradesQuery.isLoading ? '…' : gradesQuery.isError ? '—' : String(gradesQuery.data?.length ?? 0),
      detail: gradesQuery.data?.[0] ? `${gradesQuery.data[0].courseCode} · ${gradesQuery.data[0].score}/20` : 'Mes résultats',
      href: '/timetable',
    },
    {
      label: 'Réservations à venir',
      value: reservationsQuery.isLoading ? '…' : reservationsQuery.isError ? '—' : String(futureReservations.length),
      detail: 'Salles et demandes',
      href: '/reservations',
    },
  ] : isTeacher ? [
    {
      label: 'Mes cours',
      value: coursesQuery.isLoading ? '…' : coursesQuery.isError ? '—' : String(teacherCourseCount),
      detail: 'Cours affectés à mon compte',
      href: '/timetable',
    },
    {
      label: 'Prochaine séance',
      value: scheduleQuery.isLoading ? '…' : scheduleQuery.isError ? '—' : nextSession ? formatDateTime(nextSession.startsAt) : 'Aucune',
      detail: nextSession ? `${nextSession.courseCode} · ${nextSession.courseTitle}` : 'Mon emploi du temps',
      href: '/timetable',
    },
    {
      label: 'Réservations à venir',
      value: reservationsQuery.isLoading ? '…' : reservationsQuery.isError ? '—' : String(futureReservations.length),
      detail: 'Salles et demandes',
      href: '/reservations',
    },
  ] : [
    {
      label: 'Comptes campus',
      value: usersQuery.isLoading ? '…' : usersQuery.isError ? '—' : String(usersQuery.data?.totalElements ?? 0),
      detail: 'Comptes à administrer',
      href: '/admin/users',
    },
    {
      label: 'Réservations à traiter',
      value: reservationsQuery.isLoading ? '…' : reservationsQuery.isError ? '—' : String(pendingReservations),
      detail: 'Demandes en attente',
      href: '/reservations',
    },
    {
      label: 'Événements à publier',
      value: isLoading ? '…' : isError ? '—' : String(draftEvents),
      detail: 'Brouillons du campus',
      href: '/events',
    },
  ]

  return (
    <div className="dashboard-page">
      <section className="welcome-banner">
        <div className="welcome-content">
          <span className="eyebrow eyebrow-light">VOTRE ESPACE PERSONNEL</span>
          <h1>Bonjour, {user?.fullName.split(' ')[0]} <span aria-hidden="true">✦</span></h1>
          <p>La vie de votre campus se passe ici. Découvrez ce qui vous attend.</p>
          <Link className="button button-light" to="/events">Explorer les événements <span aria-hidden="true">→</span></Link>
        </div>
        <div className="welcome-art" aria-hidden="true">
          <div className="welcome-sun" />
          <div className="welcome-building building-back"><i /><i /><i /><i /></div>
          <div className="welcome-building building-front"><i /><i /><i /><i /><i /><i /></div>
          <div className="welcome-ground" />
        </div>
      </section>

      <section className="section-heading">
        <div><span className="eyebrow">À DÉCOUVRIR</span><h2>Le campus en un regard</h2></div>
        <Link className="quiet-link" to="/events">Tous les événements <span aria-hidden="true">→</span></Link>
      </section>

      <div className="overview-grid">
        <article className="overview-card">
          <div className="card-icon icon-purple"><NavIcon name="calendar" /></div>
          <div className="overview-number">{isLoading ? '—' : isError ? '!' : upcoming.length}</div>
          <strong>Événements à venir</strong>
          <p>Les prochains rendez-vous du campus</p>
          <Link to="/events" aria-label="Voir les événements" className="card-arrow">↗</Link>
        </article>
        <article className="overview-card feature-card">
          <div className="feature-topline"><span className="eyebrow">PROCHAIN RENDEZ-VOUS</span><span className="feature-dot" /></div>
          {isLoading ? (
            <p className="feature-title">Chargement des événements…</p>
          ) : isError ? (
            <p className="feature-title">Les événements sont momentanément indisponibles.</p>
          ) : nextEvent ? (
            <>
              <p className="feature-date">{formatDate(nextEvent.startsAt)}</p>
              <h3 className="feature-title">{nextEvent.title}</h3>
              <p className="feature-location">{nextEvent.location}</p>
              <Link to="/events" className="feature-link">En savoir plus <span aria-hidden="true">→</span></Link>
            </>
          ) : (
            <>
              <p className="feature-title">Le programme se prépare.</p>
              <p className="feature-location">Revenez bientôt pour découvrir les prochains rendez-vous.</p>
            </>
          )}
        </article>
      </div>

      <section className="section-heading">
        <div><span className="eyebrow">VOTRE ESPACE</span><h2>{roleLabel(user?.role)} · vos données</h2></div>
      </section>
      <div className="dashboard-role-grid">
        {roleCards.map((card) => (
          <article className="overview-card" key={card.label}>
            <div className="card-icon icon-purple"><NavIcon name="calendar" /></div>
            <div className="overview-number">{card.value}</div>
            <strong>{card.label}</strong>
            <p>{card.detail}</p>
            <Link to={card.href} aria-label={`Ouvrir ${card.label}`} className="card-arrow">↗</Link>
          </article>
        ))}
      </div>

      <section className="section-heading event-heading">
        <div><span className="eyebrow">LA VIE DU CAMPUS</span><h2>Les prochains événements</h2></div>
        <Link className="quiet-link" to="/events">Voir le calendrier <span aria-hidden="true">→</span></Link>
      </section>
      {isError ? (
        <div className="inline-error" role="status">Impossible de charger les événements. Réessayez un peu plus tard.</div>
      ) : isLoading ? (
        <LoadingInline />
      ) : upcoming.length ? (
        <div className="mini-event-list">{upcoming.slice(0, 3).map((event) => <EventRow key={event.id} event={event} />)}</div>
      ) : (
        <div className="empty-state"><span className="empty-symbol">✦</span><strong>Rien à l’horizon pour le moment</strong><p>Les événements publiés apparaîtront ici.</p></div>
      )}
    </div>
  )
}

function EventsPage() {
  const { data, isLoading, isError } = useEvents()
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [search, setSearch] = useState('')
  const events = (data?.content ?? []).filter((event) => {
    const searchable = `${event.title} ${event.description} ${event.location}`.toLocaleLowerCase('fr')
    const visibleToRole = user?.role === 'ADMIN' || event.status === 'PUBLISHED'
    return visibleToRole && searchable.includes(search.toLocaleLowerCase('fr'))
  })

  return (
    <div className="events-page">
      <section className="page-intro">
        <div><span className="eyebrow">VIE ÉTUDIANTE</span><h1>Événements</h1><p>Rencontrez, apprenez et partagez. Votre campus vous donne rendez-vous.</p></div>
        <div className="intro-decoration" aria-hidden="true"><span>✳</span><i /><i /><i /></div>
      </section>

      {(user?.role === 'ENSEIGNANT' || user?.role === 'ADMIN') && (
        <EventCreateForm onCreated={() => queryClient.invalidateQueries({ queryKey: ['events'] })} />
      )}

      <div className="events-toolbar">
        <div><h2>À venir</h2><span className="result-count">{isLoading ? 'Chargement…' : `${events.length} événement${events.length > 1 ? 's' : ''}`}</span></div>
        <label className="search-field">
          <NavIcon name="search" />
          <input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Rechercher un événement" aria-label="Rechercher un événement" />
        </label>
      </div>

      {isLoading ? <LoadingInline /> : isError ? (
        <div className="inline-error" role="alert">Impossible de charger les événements. Vérifiez que l’API Smart Campus est disponible.</div>
      ) : events.length ? (
        <div className="event-grid">{events.map((event, index) => <EventCard key={event.id} event={event} index={index} role={user?.role} />)}</div>
      ) : (
        <div className="empty-state events-empty"><span className="empty-symbol">⌕</span><strong>{search ? 'Aucun résultat trouvé' : 'Aucun événement à venir'}</strong><p>{search ? 'Essayez un autre mot-clé.' : 'Les nouvelles dates apparaîtront ici dès leur publication.'}</p></div>
      )}
    </div>
  )
}

function EventCard({ event, index, role }: { event: CampusEvent; index: number; role?: CampusUser['role'] }) {
  const [registered, setRegistered] = useState(false)
  const [notice, setNotice] = useState('')
  const queryClient = useQueryClient()
  const publishMutation = useMutation({
    mutationFn: () => apiRequest(`/events/${event.id}/publish`, { method: 'POST' }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['events'] }),
    onError: (error) => setNotice(error instanceof ApiError ? error.message : 'La publication a échoué.'),
  })
  const mutation = useMutation({
    mutationFn: async () => {
      if (!registered) {
        try {
          await apiRequest(`/events/${event.id}/registrations/me`)
          setRegistered(true)
          setNotice('Vous êtes déjà inscrit à cet événement.')
          return
        } catch (error) {
          if (!(error instanceof ApiError) || error.status !== 404) throw error
        }
        await apiRequest(`/events/${event.id}/registrations`, { method: 'POST' })
        setRegistered(true)
        setNotice('Votre inscription est confirmée.')
        return
      }
      await apiRequest(`/events/${event.id}/registrations/me`, { method: 'DELETE' })
      setRegistered(false)
      setNotice('Votre inscription a été annulée.')
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['events'] }),
    onError: (error) => {
      setNotice(error instanceof ApiError ? error.message : 'L’opération a échoué. Réessayez.')
    },
  })

  return (
    <article className={`event-card event-tone-${index % 4}`}>
      <div className="event-visual">
        <span className="event-date-badge">{formatShortDate(event.startsAt)}</span>
        <div className="event-visual-art" aria-hidden="true"><span>{['✳', '◈', '✦', '◎'][index % 4]}</span></div>
        <span className="event-type-label">{event.status === 'DRAFT' ? 'BROUILLON' : 'VIE DU CAMPUS'}</span>
      </div>
      <div className="event-card-body">
        <div className="event-meta"><span><NavIcon name="clock" />{formatTime(event.startsAt)}</span><span><NavIcon name="pin" />{event.location}</span></div>
        <h3>{event.title}</h3>
        <p className="event-description">{event.description}</p>
        <div className="event-card-bottom">
          <span className="event-capacity">{event.capacity} places</span>
          {event.status === 'DRAFT' && role === 'ADMIN' ? (
            <button type="button" className="button button-primary button-small" disabled={publishMutation.isPending} onClick={() => publishMutation.mutate()}>
              {publishMutation.isPending ? 'Publication…' : 'Publier'}
            </button>
          ) : event.status === 'PUBLISHED' && (role === 'ETUDIANT' || role === 'ADMIN') ? <button
            type="button"
            className={`button ${registered ? 'button-secondary' : 'button-primary'} button-small`}
            onClick={() => {
              setNotice('')
              mutation.mutate()
            }}
            disabled={mutation.isPending}
          >
            {mutation.isPending ? 'Un instant…' : registered ? 'Annuler' : 'Participer'}
          </button> : <span className="status-pill">{event.status === 'DRAFT' ? 'En attente' : 'Publié'}</span>}
        </div>
        {notice && <p className={notice.startsWith('Votre') ? 'event-notice' : 'event-notice event-notice-error'} role="status">{notice}</p>}
      </div>
    </article>
  )
}

function ProfilePage() {
  const { user } = useAuth()
  const fields = [
    { label: 'Nom complet', value: user?.fullName },
    { label: 'Adresse e-mail', value: user?.email },
    { label: 'Type de compte', value: roleLabel(user?.role) },
  ]

  return (
    <div className="profile-page">
      <section className="page-intro">
        <div><span className="eyebrow">VOTRE ESPACE PERSONNEL</span><h1>Mon profil</h1><p>Les informations associées à votre compte Smart Campus.</p></div>
      </section>
      <section className="profile-card">
        <div className="profile-identity">
          <div className="profile-avatar">{user?.fullName.split(/\s+/).map((part) => part[0]).join('').slice(0, 2).toUpperCase()}</div>
          <div><h2>{user?.fullName}</h2><p>{roleLabel(user?.role)}</p></div>
        </div>
        <div className="profile-fields">
          {fields.map((field) => <div className="profile-field" key={field.label}><span>{field.label}</span><strong>{field.value || '—'}</strong></div>)}
        </div>
        <p className="profile-hint">La modification des informations de profil sera bientôt disponible.</p>
      </section>
    </div>
  )
}

function EventRow({ event }: { event: CampusEvent }) {
  return (
    <article className="mini-event-row">
      <div className="mini-date"><strong>{new Intl.DateTimeFormat('fr-FR', { day: '2-digit' }).format(new Date(event.startsAt))}</strong><span>{new Intl.DateTimeFormat('fr-FR', { month: 'short' }).format(new Date(event.startsAt)).replace('.', '')}</span></div>
      <div className="mini-event-copy"><h3>{event.title}</h3><p><span><NavIcon name="clock" />{formatTime(event.startsAt)}</span><span><NavIcon name="pin" />{event.location}</span></p></div>
      <Link to="/events" className="row-arrow" aria-label={`Découvrir ${event.title}`}>↗</Link>
    </article>
  )
}

function useEvents() {
  return useQuery({
    queryKey: ['events'],
    queryFn: async () => {
      const page = await apiRequest<EventPage>('/events?page=0&size=100')
      return { ...page, loadedAt: Date.now() }
    },
    staleTime: 30_000,
  })
}

function LoadingInline() {
  return <div className="loading-inline" role="status"><span className="spinner" />Chargement des informations du campus…</div>
}

function LoadingScreen() {
  return <main className="loading-screen"><span className="spinner" /><p>Préparation de votre espace…</p></main>
}

function NavIcon({ name }: { name: 'home' | 'calendar' | 'user' | 'logout' | 'search' | 'clock' | 'pin' }) {
  const paths: Record<typeof name, React.ReactNode> = {
    home: <><path d="m3 10 9-7 9 7" /><path d="M5 9v11h14V9M9 20v-6h6v6" /></>,
    calendar: <><rect x="3" y="5" width="18" height="16" rx="2" /><path d="M16 3v4M8 3v4M3 10h18" /></>,
    user: <><circle cx="12" cy="8" r="4" /><path d="M5 21a7 7 0 0 1 14 0" /></>,
    logout: <><path d="M10 17l5-5-5-5M15 12H3" /><path d="M12 3h7a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-7" /></>,
    search: <><circle cx="11" cy="11" r="7" /><path d="m20 20-4-4" /></>,
    clock: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
    pin: <><path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0Z" /><circle cx="12" cy="10" r="2" /></>,
  }

  return <svg className="nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date(value))
}

function formatDateTime(value: string) {
  return `${formatDate(value)} à ${formatTime(value)}`
}

function formatShortDate(value: string) {
  const date = new Date(value)
  return <><strong>{new Intl.DateTimeFormat('fr-FR', { day: '2-digit' }).format(date)}</strong><span>{new Intl.DateTimeFormat('fr-FR', { month: 'short' }).format(date).replace('.', '')}</span></>
}

function formatTime(value: string) {
  return new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' }).format(new Date(value))
}

function roleLabel(role?: CampusUser['role']) {
  switch (role) {
    case 'ETUDIANT': return 'Étudiant'
    case 'ENSEIGNANT': return 'Enseignant'
    case 'ADMIN': return 'Administration'
    default: return 'Membre du campus'
  }
}

export default App
