import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError, apiRequest } from './api/client'
import { useAuth } from './auth/useAuth'

interface ApiPage<T> {
  content: T[]
  totalElements: number
}

interface Room {
  id: string
  name: string
  code: string
  capacity: number
  status: string
}

interface Department {
  id: string
  code: string
  name: string
  active: boolean
}

interface Building {
  id: string
  code: string
  name: string
  address: string
  active: boolean
}

interface ManagedRoom extends Room {
  buildingId: string
  buildingName: string
  type: string
}

interface Reservation {
  id: string
  roomId: string
  roomName: string
  requesterId: string
  purpose: string
  startsAt: string
  endsAt: string
  status: string
  decisionNote?: string
}

interface ManagedUser {
  id: string
  email: string
  fullName: string
  role: 'ETUDIANT' | 'ENSEIGNANT' | 'ADMIN'
}

interface Notification {
  id: string
  type: string
  title: string
  message: string
  createdAt: string
  read: boolean
}

interface Course {
  id: string
  code: string
  title: string
  description: string
  departmentCode: string
  studyYear: number
  teacherId: string
}

interface CourseSession {
  id: string
  courseId: string
  courseCode: string
  courseTitle: string
  departmentCode: string
  studyYear: number
  teacherId: string
  roomId: string | null
  startsAt: string
  endsAt: string
}

interface CourseEnrollment {
  id: string
  courseId: string
  courseCode: string
  courseTitle: string
  studentId: string
  status: 'REQUESTED' | 'ENROLLED' | 'REJECTED'
  createdAt: string
}

interface CourseGrade {
  id: string
  courseId: string
  courseCode: string
  courseTitle: string
  studentId: string
  score: number
  feedback?: string
  updatedAt: string
}

interface CourseAnnouncementResult {
  eventId: string
  recipientCount: number
}

const userRoles: ManagedUser['role'][] = ['ETUDIANT', 'ENSEIGNANT', 'ADMIN']

export function TimetablePage() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const isAdmin = user?.role === 'ADMIN'
  const canManage = isAdmin || user?.role === 'ENSEIGNANT'
  const [code, setCode] = useState('')
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [departmentCode, setDepartmentCode] = useState('')
  const [studyYear, setStudyYear] = useState('1')
  const [teacherId, setTeacherId] = useState('')
  const [courseId, setCourseId] = useState('')
  const [roomId, setRoomId] = useState('')
  const [startsAt, setStartsAt] = useState('')
  const [endsAt, setEndsAt] = useState('')
  const [scores, setScores] = useState<Record<string, string>>({})
  const [announcementTitle, setAnnouncementTitle] = useState('')
  const [announcementMessage, setAnnouncementMessage] = useState('')
  const [announcementStatus, setAnnouncementStatus] = useState('')
  const [formError, setFormError] = useState('')
  const [sessionError, setSessionError] = useState('')
  const [academicError, setAcademicError] = useState('')
  const isStudent = user?.role === 'ETUDIANT'
  const coursesQuery = useQuery({
    queryKey: ['courses'],
    queryFn: () => apiRequest<ApiPage<Course>>('/courses?page=0&size=100'),
  })
  const roomsQuery = useQuery({
    queryKey: ['rooms'],
    queryFn: () => apiRequest<Room[]>('/rooms'),
  })
  const sessionsQuery = useQuery({
    queryKey: ['timetable'],
    queryFn: () => apiRequest<CourseSession[]>(`/timetable?from=${encodeURIComponent(new Date().toISOString())}`),
  })
  const studentEnrollmentsQuery = useQuery({
    queryKey: ['enrollments', user?.id],
    queryFn: () => apiRequest<CourseEnrollment[]>('/enrollments/me'),
    enabled: isStudent,
  })
  const studentGradesQuery = useQuery({
    queryKey: ['grades', user?.id],
    queryFn: () => apiRequest<CourseGrade[]>('/grades/me'),
    enabled: isStudent,
  })
  const courseEnrollmentsQuery = useQuery({
    queryKey: ['course-enrollments', courseId],
    queryFn: () => apiRequest<CourseEnrollment[]>(`/enrollments?courseId=${encodeURIComponent(courseId)}`),
    enabled: Boolean(canManage && courseId),
  })
  const teacherCourses = (coursesQuery.data?.content ?? []).filter((course) =>
    isAdmin || course.teacherId === user?.id)
  const createCourse = useMutation({
    mutationFn: () => apiRequest<Course>('/courses', {
      method: 'POST',
      body: JSON.stringify({
        code: code.trim(),
        title: title.trim(),
        description: description.trim(),
        departmentCode: departmentCode.trim(),
        studyYear: Number(studyYear),
        ...(isAdmin ? { teacherId: teacherId.trim() } : {}),
      }),
    }),
    onSuccess: async () => {
      setCode('')
      setTitle('')
      setDescription('')
      setDepartmentCode('')
      setTeacherId('')
      setFormError('')
      await queryClient.invalidateQueries({ queryKey: ['courses'] })
    },
    onError: (error) => setFormError(messageFor(error)),
  })
  const createSession = useMutation({
    mutationFn: () => apiRequest<CourseSession>('/timetable', {
      method: 'POST',
      body: JSON.stringify({
        courseId,
        roomId: roomId || null,
        startsAt: new Date(startsAt).toISOString(),
        endsAt: new Date(endsAt).toISOString(),
      }),
    }),
    onSuccess: async () => {
      setRoomId('')
      setStartsAt('')
      setEndsAt('')
      setSessionError('')
      await queryClient.invalidateQueries({ queryKey: ['timetable'] })
    },
    onError: (error) => setSessionError(messageFor(error)),
  })
  const requestEnrollment = useMutation({
    mutationFn: (requestedCourseId: string) => apiRequest<CourseEnrollment>('/enrollments', {
      method: 'POST',
      body: JSON.stringify({ courseId: requestedCourseId }),
    }),
    onSuccess: async () => {
      setAcademicError('')
      await queryClient.invalidateQueries({ queryKey: ['enrollments', user?.id] })
    },
    onError: (error) => setAcademicError(messageFor(error)),
  })
  const decideEnrollment = useMutation({
    mutationFn: ({ id, approved }: { id: string; approved: boolean }) => apiRequest<CourseEnrollment>(`/enrollments/${id}`, {
      method: 'PATCH',
      body: JSON.stringify({ approved }),
    }),
    onSuccess: async () => {
      setAcademicError('')
      await queryClient.invalidateQueries({ queryKey: ['course-enrollments', courseId] })
    },
    onError: (error) => setAcademicError(messageFor(error)),
  })
  const saveGrade = useMutation({
    mutationFn: (studentId: string) => apiRequest<CourseGrade>('/grades', {
      method: 'PUT',
      body: JSON.stringify({
        courseId,
        studentId,
        score: Number(scores[studentId]),
      }),
    }),
    onSuccess: async () => {
      setAcademicError('')
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['grades', user?.id] }),
        queryClient.invalidateQueries({ queryKey: ['course-grades', courseId] }),
      ])
    },
    onError: (error) => setAcademicError(messageFor(error)),
  })
  const sendAnnouncement = useMutation({
    mutationFn: () => apiRequest<CourseAnnouncementResult>(`/courses/${courseId}/announcements`, {
      method: 'POST',
      body: JSON.stringify({ title: announcementTitle.trim(), message: announcementMessage.trim() }),
    }),
    onSuccess: (result) => {
      setAnnouncementTitle('')
      setAnnouncementMessage('')
      setAcademicError('')
      setAnnouncementStatus(`Annonce envoyée à ${result.recipientCount} étudiant(s).`)
    },
    onError: (error) => setAcademicError(messageFor(error)),
  })
  const courseGradesQuery = useQuery({
    queryKey: ['course-grades', courseId],
    queryFn: () => apiRequest<CourseGrade[]>(`/grades?courseId=${encodeURIComponent(courseId)}`),
    enabled: Boolean(canManage && courseId),
  })

  function submitCourse(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError('')
    createCourse.mutate()
  }

  function submitSession(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSessionError('')
    if (!courseId || !startsAt || !endsAt || Date.parse(endsAt) <= Date.parse(startsAt)) {
      setSessionError('Choisissez un cours et une plage horaire valide.')
      return
    }
    createSession.mutate()
  }

  return (
    <div className="role-page">
      <section className="page-intro"><div><span className="eyebrow">ENSEIGNEMENT</span><h1>Cours & emploi du temps</h1>
        <p>Consultez le catalogue des cours et les prochaines séances planifiées.</p></div></section>

      {canManage && (
        <section className="role-panel">
          <h2>Créer un cours</h2>
          <form className="role-form" onSubmit={submitCourse}>
            <label className="field"><span>Code du cours</span><input value={code} onChange={(event) => setCode(event.target.value)} maxLength={30} required /></label>
            <label className="field"><span>Intitulé</span><input value={title} onChange={(event) => setTitle(event.target.value)} maxLength={160} required /></label>
            <label className="field"><span>Filière (code)</span><input value={departmentCode} onChange={(event) => setDepartmentCode(event.target.value)} maxLength={30} required /></label>
            <label className="field"><span>Année d'étude</span><input type="number" min={1} max={8} value={studyYear} onChange={(event) => setStudyYear(event.target.value)} required /></label>
            {isAdmin && <label className="field"><span>Identifiant enseignant (UUID)</span><input value={teacherId} onChange={(event) => setTeacherId(event.target.value)} required /></label>}
            <label className="field event-description-field"><span>Description</span><textarea value={description} onChange={(event) => setDescription(event.target.value)} maxLength={4000} rows={2} required /></label>
            {formError && <p className="form-error role-form-error" role="alert">{formError}</p>}
            <button className="button button-primary button-small" disabled={createCourse.isPending}>{createCourse.isPending ? 'Création…' : 'Créer le cours'}</button>
          </form>
        </section>
      )}

      {canManage && (
        <section className="role-panel">
          <h2>Planifier une séance</h2>
          <form className="role-form" onSubmit={submitSession}>
            <label className="field"><span>Cours</span><select value={courseId} onChange={(event) => { setCourseId(event.target.value); setAnnouncementStatus('') }} required>
              <option value="">Choisir un cours</option>
              {teacherCourses.map((course) => <option key={course.id} value={course.id}>{course.code} · {course.title}</option>)}
            </select></label>
            <label className="field"><span>Salle (facultatif)</span><select value={roomId} onChange={(event) => setRoomId(event.target.value)} disabled={roomsQuery.isLoading}>
              <option value="">{roomsQuery.isLoading ? 'Chargement des salles…' : 'Aucune salle'}</option>
              {(roomsQuery.data ?? []).filter((room) => room.status === 'AVAILABLE').map((room) => (
                <option key={room.id} value={room.id}>{room.name} · {room.code}</option>
              ))}
            </select></label>
            {roomsQuery.isError && <p className="inline-error">Impossible de charger les salles disponibles.</p>}
            <label className="field"><span>Début</span><input type="datetime-local" value={startsAt} onChange={(event) => setStartsAt(event.target.value)} required /></label>
            <label className="field"><span>Fin</span><input type="datetime-local" value={endsAt} onChange={(event) => setEndsAt(event.target.value)} required /></label>
            {sessionError && <p className="form-error role-form-error" role="alert">{sessionError}</p>}
            <button className="button button-primary button-small" disabled={createSession.isPending || coursesQuery.isLoading || !teacherCourses.length}>{createSession.isPending ? 'Planification…' : 'Planifier'}</button>
          </form>
        </section>
      )}

      <section className="role-panel">
        <h2>Emploi du temps</h2>
        {sessionsQuery.isLoading ? <p className="role-muted">Chargement des séances…</p>
          : sessionsQuery.isError ? <p className="inline-error">Impossible de charger l'emploi du temps.</p>
            : sessionsQuery.data?.length ? <div className="role-list">{sessionsQuery.data.map((session) => (
              <article className="role-list-item" key={session.id}>
                <div><strong>{session.courseCode} · {session.courseTitle}</strong><p>{session.departmentCode} · Année {session.studyYear}{session.roomId ? ` · Salle ${roomsQuery.data?.find((room) => room.id === session.roomId)?.code ?? session.roomId}` : ''}</p>
                  <small>{formatDateTime(session.startsAt)} – {formatDateTime(session.endsAt)}</small></div>
              </article>
            ))}</div> : <p className="role-muted">Aucune séance planifiée.</p>}
      </section>

      <section className="role-panel">
        <h2>Catalogue des cours</h2>
        {coursesQuery.isLoading ? <p className="role-muted">Chargement des cours…</p>
          : coursesQuery.isError ? <p className="inline-error">Impossible de charger le catalogue.</p>
            : coursesQuery.data?.content.length ? <div className="role-list">{coursesQuery.data.content.map((course) => (
              <article className="role-list-item" key={course.id}>
                <div><strong>{course.code} · {course.title}</strong><p>{course.departmentCode} · Année {course.studyYear}</p><small>{course.description}</small></div>
                {isStudent && (() => {
                  const enrollment = studentEnrollmentsQuery.data?.find((item) => item.courseId === course.id)
                  return enrollment
                    ? <span className={`status-pill status-${enrollment.status.toLowerCase()}`}>{enrollment.status}</span>
                    : <button className="button button-secondary button-small" disabled={requestEnrollment.isPending} onClick={() => requestEnrollment.mutate(course.id)}>Demander l’inscription</button>
                })()}
              </article>
            ))}</div> : <p className="role-muted">Aucun cours enregistré.</p>}
      </section>

      {academicError && <p className="form-error" role="alert">{academicError}</p>}

      {isStudent && (
        <section className="role-panel">
          <h2>Mes résultats</h2>
          {studentGradesQuery.isLoading ? <p className="role-muted">Chargement des résultats…</p>
            : studentGradesQuery.isError ? <p className="inline-error">Impossible de charger les résultats.</p>
              : studentGradesQuery.data?.length ? <div className="role-list">{studentGradesQuery.data.map((grade) => (
                <article className="role-list-item" key={grade.id}>
                  <div><strong>{grade.courseCode} · {grade.courseTitle}</strong><p>Note : {grade.score} / 20</p>
                    {grade.feedback && <small>{grade.feedback}</small>}</div>
                </article>
              ))}</div> : <p className="role-muted">Aucun résultat publié pour le moment.</p>}
        </section>
      )}

      {canManage && courseId && (
        <section className="role-panel">
          <h2>Inscriptions & résultats</h2>
          {courseEnrollmentsQuery.isLoading ? <p className="role-muted">Chargement des inscriptions…</p>
            : courseEnrollmentsQuery.isError ? <p className="inline-error">Impossible de charger les inscriptions.</p>
              : courseEnrollmentsQuery.data?.length ? <div className="role-list">{courseEnrollmentsQuery.data.map((enrollment) => {
                const grade = courseGradesQuery.data?.find((item) => item.studentId === enrollment.studentId)
                const scoreValue = scores[enrollment.studentId] ?? (grade ? String(grade.score) : '')
                return (
                  <article className="role-list-item" key={enrollment.id}>
                    <div><strong>Étudiant · {enrollment.studentId}</strong><p>Inscription : {enrollment.status}</p>
                      {grade && <small>Résultat actuel : {grade.score} / 20</small>}</div>
                    <div className="role-actions">
                      {enrollment.status === 'REQUESTED' && <>
                        <button className="button button-primary button-small" disabled={decideEnrollment.isPending} onClick={() => decideEnrollment.mutate({ id: enrollment.id, approved: true })}>Accepter</button>
                        <button className="button button-secondary button-small" disabled={decideEnrollment.isPending} onClick={() => decideEnrollment.mutate({ id: enrollment.id, approved: false })}>Refuser</button>
                      </>}
                      {enrollment.status === 'ENROLLED' && <>
                        <label className="field"><span>Note / 20</span><input type="number" min={0} max={20} step="0.01" value={scoreValue} onChange={(event) => setScores((current) => ({ ...current, [enrollment.studentId]: event.target.value }))} /></label>
                        <button className="button button-primary button-small" disabled={saveGrade.isPending || !scoreValue.trim()} onClick={() => saveGrade.mutate(enrollment.studentId)}>Enregistrer la note</button>
                      </>}
                    </div>
                  </article>
                )
              })}</div> : <p className="role-muted">Aucune demande d’inscription pour ce cours.</p>}
          <form className="role-form" onSubmit={(event) => { event.preventDefault(); sendAnnouncement.mutate() }}>
            <label className="field"><span>Titre de l’annonce</span><input value={announcementTitle} onChange={(event) => setAnnouncementTitle(event.target.value)} maxLength={160} required /></label>
            <label className="field event-description-field"><span>Message aux étudiants inscrits</span><textarea value={announcementMessage} onChange={(event) => setAnnouncementMessage(event.target.value)} maxLength={1000} rows={2} required /></label>
            <button className="button button-secondary button-small" disabled={sendAnnouncement.isPending}>{sendAnnouncement.isPending ? 'Envoi…' : 'Envoyer aux étudiants inscrits'}</button>
          </form>
          {announcementStatus && <p className="role-muted" role="status">{announcementStatus}</p>}
        </section>
      )}
    </div>
  )
}

export function ReservationsPage() {
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMIN'
  const queryClient = useQueryClient()
  const [roomId, setRoomId] = useState('')
  const [purpose, setPurpose] = useState('')
  const [startsAt, setStartsAt] = useState('')
  const [endsAt, setEndsAt] = useState('')
  const [formError, setFormError] = useState('')
  const [actionError, setActionError] = useState('')
  const roomsQuery = useQuery({
    queryKey: ['rooms'],
    queryFn: () => apiRequest<Room[]>('/rooms'),
    enabled: !isAdmin,
  })
  const reservationsQuery = useQuery({
    queryKey: ['reservations', isAdmin ? 'all' : user?.id],
    queryFn: async () => {
      if (isAdmin) {
        const page = await apiRequest<ApiPage<Reservation>>('/reservations/admin?page=0&size=100')
        return page.content
      }
      return apiRequest<Reservation[]>('/reservations/me')
    },
    enabled: Boolean(user),
  })
  const createReservation = useMutation({
    mutationFn: () => apiRequest<Reservation>('/reservations', {
      method: 'POST',
      body: JSON.stringify({
        roomId,
        purpose: purpose.trim(),
        startsAt: new Date(startsAt).toISOString(),
        endsAt: new Date(endsAt).toISOString(),
      }),
    }),
    onSuccess: async () => {
      setPurpose('')
      setFormError('')
      await queryClient.invalidateQueries({ queryKey: ['reservations'] })
    },
    onError: (error) => setFormError(messageFor(error)),
  })
  const reservationAction = useMutation({
    mutationFn: ({ id, approved }: { id: string; approved?: boolean }) => approved === undefined
      ? apiRequest(`/reservations/${id}`, { method: 'DELETE' })
      : apiRequest(`/reservations/${id}/decision`, {
        method: 'PUT',
        body: JSON.stringify({ approved, note: approved ? 'Validée par l’administration' : 'Refusée par l’administration' }),
      }),
    onSuccess: () => {
      setActionError('')
      return queryClient.invalidateQueries({ queryKey: ['reservations'] })
    },
    onError: (error) => setActionError(messageFor(error)),
  })

  function submitReservation(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError('')
    if (!roomId || !startsAt || !endsAt || Date.parse(endsAt) <= Date.parse(startsAt)) {
      setFormError('Choisissez une salle et une plage horaire valide.')
      return
    }
    createReservation.mutate()
  }

  return (
    <div className="role-page">
      <section className="page-intro">
        <div><span className="eyebrow">{isAdmin ? 'GESTION DU CAMPUS' : 'VOTRE ESPACE PERSONNEL'}</span><h1>{isAdmin ? 'Réservations de salles' : 'Salles & réservations'}</h1>
          <p>{isAdmin ? 'Consultez et traitez les demandes de réservation.' : 'Demandez une salle et suivez vos réservations.'}</p></div>
      </section>

      {!isAdmin && (
        <section className="role-panel">
          <h2>Demander une salle</h2>
          {roomsQuery.isError ? <p className="inline-error">Impossible de charger les salles disponibles.</p> : (
            <form className="role-form reservation-form" onSubmit={submitReservation}>
              <label className="field"><span>Salle</span>
                <select value={roomId} onChange={(event) => setRoomId(event.target.value)} required disabled={roomsQuery.isLoading}>
                  <option value="">{roomsQuery.isLoading ? 'Chargement…' : 'Choisir une salle'}</option>
                  {(roomsQuery.data ?? []).filter((room) => room.status === 'AVAILABLE').map((room) => (
                    <option key={room.id} value={room.id}>{room.name} · {room.capacity} places</option>
                  ))}
                </select>
              </label>
              <label className="field"><span>Motif</span><input value={purpose} onChange={(event) => setPurpose(event.target.value)} maxLength={200} required /></label>
              <label className="field"><span>Début</span><input type="datetime-local" value={startsAt} onChange={(event) => setStartsAt(event.target.value)} required /></label>
              <label className="field"><span>Fin</span><input type="datetime-local" value={endsAt} onChange={(event) => setEndsAt(event.target.value)} required /></label>
              {formError && <p className="form-error role-form-error" role="alert">{formError}</p>}
              <button className="button button-primary button-small" disabled={createReservation.isPending || roomsQuery.isLoading}>
                {createReservation.isPending ? 'Envoi…' : 'Envoyer la demande'}
              </button>
            </form>
          )}
        </section>
      )}

      <section className="role-panel">
        <h2>{isAdmin ? 'Demandes à traiter et historique' : 'Mes demandes'}</h2>
        {actionError && <p className="form-error" role="alert">{actionError}</p>}
        {reservationsQuery.isLoading ? <p className="role-muted">Chargement des réservations…</p>
          : reservationsQuery.isError ? <p className="inline-error">Impossible de charger les réservations.</p>
            : reservationsQuery.data?.length ? (
              <div className="role-list">
                {reservationsQuery.data.map((reservation) => (
                  <article className="role-list-item" key={reservation.id}>
                    <div><strong>{reservation.roomName}</strong><p>{reservation.purpose}</p>
                      <small>{formatDateTime(reservation.startsAt)} – {formatDateTime(reservation.endsAt)}</small>
                      {reservation.decisionNote && <small className="role-note">{reservation.decisionNote}</small>}
                    </div>
                    <div className="role-actions">
                      <span className={`status-pill status-${reservation.status.toLowerCase()}`}>{reservation.status}</span>
                      {isAdmin && reservation.status === 'REQUESTED' ? <>
                        <button className="button button-primary button-small" onClick={() => reservationAction.mutate({ id: reservation.id, approved: true })}>Approuver</button>
                        <button className="button button-secondary button-small" onClick={() => reservationAction.mutate({ id: reservation.id, approved: false })}>Refuser</button>
                      </> : (!isAdmin && ['REQUESTED', 'APPROVED'].includes(reservation.status)) && (
                        <button className="button button-secondary button-small" onClick={() => reservationAction.mutate({ id: reservation.id })}>Annuler</button>
                      )}
                      {isAdmin && reservation.status === 'APPROVED' && (
                        <button className="button button-secondary button-small" onClick={() => reservationAction.mutate({ id: reservation.id })}>Annuler</button>
                      )}
                    </div>
                  </article>
                ))}
              </div>
            ) : <p className="role-muted">Aucune réservation pour le moment.</p>}
      </section>
    </div>
  )
}

export function AdminUsersPage() {
  const queryClient = useQueryClient()
  const [email, setEmail] = useState('')
  const [fullName, setFullName] = useState('')
  const [password, setPassword] = useState('')
  const [role, setRole] = useState<ManagedUser['role']>('ETUDIANT')
  const [formError, setFormError] = useState('')
  const [roleError, setRoleError] = useState('')
  const usersQuery = useQuery({
    queryKey: ['admin-users'],
    queryFn: async () => (await apiRequest<ApiPage<ManagedUser>>('/users/admin?page=0&size=100')).content,
  })
  const createUser = useMutation({
    mutationFn: () => apiRequest<ManagedUser>('/users/admin', {
      method: 'POST',
      body: JSON.stringify({ email: email.trim(), fullName: fullName.trim(), password, role }),
    }),
    onSuccess: async () => {
      setEmail('')
      setFullName('')
      setPassword('')
      setFormError('')
      await queryClient.invalidateQueries({ queryKey: ['admin-users'] })
    },
    onError: (error) => setFormError(messageFor(error)),
  })
  const changeRole = useMutation({
    mutationFn: ({ id, role: nextRole }: { id: string; role: ManagedUser['role'] }) => apiRequest<ManagedUser>(`/users/admin/${id}/role`, {
      method: 'PUT',
      body: JSON.stringify({ role: nextRole }),
    }),
    onSuccess: () => {
      setRoleError('')
      return queryClient.invalidateQueries({ queryKey: ['admin-users'] })
    },
    onError: (error) => setRoleError(messageFor(error)),
  })

  function submitUser(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError('')
    createUser.mutate()
  }

  return (
    <div className="role-page">
      <section className="page-intro"><div><span className="eyebrow">ADMINISTRATION</span><h1>Gestion des comptes</h1><p>Créez les comptes du campus et attribuez leurs rôles.</p></div></section>
      <section className="role-panel">
        <h2>Créer un compte</h2>
        <form className="role-form admin-user-form" onSubmit={submitUser}>
          <label className="field"><span>Nom complet</span><input value={fullName} onChange={(event) => setFullName(event.target.value)} minLength={2} maxLength={120} required /></label>
          <label className="field"><span>Adresse e-mail</span><input type="email" value={email} onChange={(event) => setEmail(event.target.value)} maxLength={320} required /></label>
          <label className="field"><span>Mot de passe initial</span><input type="password" value={password} onChange={(event) => setPassword(event.target.value)} minLength={12} maxLength={72} required /><small>12 caractères min. avec majuscule, minuscule, chiffre et symbole.</small></label>
          <label className="field"><span>Rôle</span><select value={role} onChange={(event) => setRole(event.target.value as ManagedUser['role'])}>{userRoles.map((item) => <option key={item} value={item}>{roleName(item)}</option>)}</select></label>
          {formError && <p className="form-error role-form-error" role="alert">{formError}</p>}
          <button className="button button-primary button-small" disabled={createUser.isPending}>{createUser.isPending ? 'Création…' : 'Créer le compte'}</button>
        </form>
      </section>
      <section className="role-panel">
        <h2>Comptes existants</h2>
        {roleError && <p className="form-error" role="alert">{roleError}</p>}
        {usersQuery.isLoading ? <p className="role-muted">Chargement des comptes…</p>
          : usersQuery.isError ? <p className="inline-error">Impossible de charger les comptes.</p>
            : <div className="role-list">{(usersQuery.data ?? []).map((managedUser) => (
              <article className="role-list-item" key={managedUser.id}>
                <div><strong>{managedUser.fullName}</strong><p>{managedUser.email}</p></div>
                <label className="role-select" aria-label={`Rôle de ${managedUser.fullName}`}>
                  <select value={managedUser.role} onChange={(event) => changeRole.mutate({ id: managedUser.id, role: event.target.value as ManagedUser['role'] })} disabled={changeRole.isPending}>
                    {userRoles.map((item) => <option key={item} value={item}>{roleName(item)}</option>)}
                  </select>
                </label>
              </article>
            ))}</div>}
      </section>
    </div>
  )
}

export function AdminCampusPage() {
  const queryClient = useQueryClient()
  const [departmentCode, setDepartmentCode] = useState('')
  const [departmentName, setDepartmentName] = useState('')
  const [buildingCode, setBuildingCode] = useState('')
  const [buildingName, setBuildingName] = useState('')
  const [buildingAddress, setBuildingAddress] = useState('')
  const [roomBuildingId, setRoomBuildingId] = useState('')
  const [roomCode, setRoomCode] = useState('')
  const [roomName, setRoomName] = useState('')
  const [roomCapacity, setRoomCapacity] = useState('30')
  const [roomType, setRoomType] = useState('CLASSROOM')
  const [departmentError, setDepartmentError] = useState('')
  const [buildingError, setBuildingError] = useState('')
  const [roomError, setRoomError] = useState('')
  const departmentsQuery = useQuery({
    queryKey: ['admin-departments'],
    queryFn: () => apiRequest<Department[]>('/departments'),
  })
  const buildingsQuery = useQuery({
    queryKey: ['admin-buildings'],
    queryFn: () => apiRequest<Building[]>('/buildings'),
  })
  const roomsQuery = useQuery({
    queryKey: ['admin-rooms'],
    queryFn: () => apiRequest<ManagedRoom[]>('/rooms'),
  })
  const createDepartment = useMutation({
    mutationFn: () => apiRequest<Department>('/departments', {
      method: 'POST',
      body: JSON.stringify({ code: departmentCode.trim(), name: departmentName.trim(), active: true }),
    }),
    onSuccess: async () => {
      setDepartmentCode('')
      setDepartmentName('')
      setDepartmentError('')
      await queryClient.invalidateQueries({ queryKey: ['admin-departments'] })
    },
    onError: (error) => setDepartmentError(messageFor(error)),
  })
  const createBuilding = useMutation({
    mutationFn: () => apiRequest<Building>('/buildings', {
      method: 'POST',
      body: JSON.stringify({
        code: buildingCode.trim(),
        name: buildingName.trim(),
        address: buildingAddress.trim(),
      }),
    }),
    onSuccess: async () => {
      setBuildingCode('')
      setBuildingName('')
      setBuildingAddress('')
      setBuildingError('')
      await queryClient.invalidateQueries({ queryKey: ['admin-buildings'] })
    },
    onError: (error) => setBuildingError(messageFor(error)),
  })
  const createRoom = useMutation({
    mutationFn: () => apiRequest<ManagedRoom>('/rooms', {
      method: 'POST',
      body: JSON.stringify({
        buildingId: roomBuildingId,
        code: roomCode.trim(),
        name: roomName.trim(),
        capacity: Number(roomCapacity),
        type: roomType,
      }),
    }),
    onSuccess: async () => {
      setRoomCode('')
      setRoomName('')
      setRoomCapacity('30')
      setRoomError('')
      await queryClient.invalidateQueries({ queryKey: ['admin-rooms'] })
      await queryClient.invalidateQueries({ queryKey: ['rooms'] })
    },
    onError: (error) => setRoomError(messageFor(error)),
  })

  return (
    <div className="role-page">
      <section className="page-intro"><div><span className="eyebrow">ADMINISTRATION</span><h1>Filières & salles</h1>
        <p>Consultez les ressources du campus et ajoutez des filières, bâtiments et salles.</p></div></section>

      <section className="role-panel">
        <h2>Filières <span className="result-count">{departmentsQuery.data?.length ?? 0}</span></h2>
        <form className="role-form" onSubmit={(event) => { event.preventDefault(); setDepartmentError(''); createDepartment.mutate() }}>
          <label className="field"><span>Code</span><input value={departmentCode} onChange={(event) => setDepartmentCode(event.target.value)} minLength={2} maxLength={20} pattern="[A-Za-z0-9_-]+" required /></label>
          <label className="field"><span>Nom de la filière</span><input value={departmentName} onChange={(event) => setDepartmentName(event.target.value)} maxLength={120} required /></label>
          {departmentError && <p className="form-error role-form-error" role="alert">{departmentError}</p>}
          <button className="button button-primary button-small" disabled={createDepartment.isPending}>{createDepartment.isPending ? 'Création…' : 'Ajouter la filière'}</button>
        </form>
        {departmentsQuery.isError ? <p className="inline-error">Impossible de charger les filières.</p>
          : departmentsQuery.data?.length ? <div className="role-list">{departmentsQuery.data.map((department) => (
            <article className="role-list-item" key={department.id}>
              <div><strong>{department.code} · {department.name}</strong><p>{department.active ? 'Active' : 'Inactive'}</p></div>
            </article>
          ))}</div> : departmentsQuery.isLoading ? <p className="role-muted">Chargement des filières…</p> : <p className="role-muted">Aucune filière enregistrée.</p>}
      </section>

      <section className="role-panel">
        <h2>Bâtiments <span className="result-count">{buildingsQuery.data?.length ?? 0}</span></h2>
        <form className="role-form" onSubmit={(event) => { event.preventDefault(); setBuildingError(''); createBuilding.mutate() }}>
          <label className="field"><span>Code</span><input value={buildingCode} onChange={(event) => setBuildingCode(event.target.value)} minLength={2} maxLength={20} pattern="[A-Za-z0-9_-]+" required /></label>
          <label className="field"><span>Nom du bâtiment</span><input value={buildingName} onChange={(event) => setBuildingName(event.target.value)} maxLength={120} required /></label>
          <label className="field"><span>Adresse</span><input value={buildingAddress} onChange={(event) => setBuildingAddress(event.target.value)} maxLength={240} required /></label>
          {buildingError && <p className="form-error role-form-error" role="alert">{buildingError}</p>}
          <button className="button button-primary button-small" disabled={createBuilding.isPending}>{createBuilding.isPending ? 'Création…' : 'Ajouter le bâtiment'}</button>
        </form>
        {buildingsQuery.isError ? <p className="inline-error">Impossible de charger les bâtiments.</p>
          : buildingsQuery.data?.length ? <div className="role-list">{buildingsQuery.data.map((building) => (
            <article className="role-list-item" key={building.id}>
              <div><strong>{building.code} · {building.name}</strong><p>{building.address}</p></div>
            </article>
          ))}</div> : buildingsQuery.isLoading ? <p className="role-muted">Chargement des bâtiments…</p> : <p className="role-muted">Aucun bâtiment enregistré.</p>}
      </section>

      <section className="role-panel">
        <h2>Salles <span className="result-count">{roomsQuery.data?.length ?? 0}</span></h2>
        <form className="role-form" onSubmit={(event) => { event.preventDefault(); setRoomError(''); createRoom.mutate() }}>
          <label className="field"><span>Bâtiment</span><select value={roomBuildingId} onChange={(event) => setRoomBuildingId(event.target.value)} required disabled={buildingsQuery.isLoading || !buildingsQuery.data?.length}>
            <option value="">{buildingsQuery.isLoading ? 'Chargement…' : 'Choisir un bâtiment'}</option>
            {(buildingsQuery.data ?? []).map((building) => <option key={building.id} value={building.id}>{building.name}</option>)}
          </select></label>
          <label className="field"><span>Code</span><input value={roomCode} onChange={(event) => setRoomCode(event.target.value)} maxLength={20} pattern="[A-Za-z0-9_-]+" required /></label>
          <label className="field"><span>Nom de la salle</span><input value={roomName} onChange={(event) => setRoomName(event.target.value)} maxLength={120} required /></label>
          <label className="field"><span>Capacité</span><input type="number" value={roomCapacity} onChange={(event) => setRoomCapacity(event.target.value)} min={1} max={1000} required /></label>
          <label className="field"><span>Type</span><select value={roomType} onChange={(event) => setRoomType(event.target.value)}>
            <option value="CLASSROOM">Salle de cours</option>
            <option value="LABORATORY">Laboratoire</option>
            <option value="AMPHITHEATER">Amphithéâtre</option>
            <option value="MEETING_ROOM">Salle de réunion</option>
          </select></label>
          {roomError && <p className="form-error role-form-error" role="alert">{roomError}</p>}
          <button className="button button-primary button-small" disabled={createRoom.isPending || buildingsQuery.isLoading || !buildingsQuery.data?.length}>{createRoom.isPending ? 'Création…' : 'Ajouter la salle'}</button>
        </form>
        {roomsQuery.isError ? <p className="inline-error">Impossible de charger les salles.</p>
          : roomsQuery.data?.length ? <div className="role-list">{roomsQuery.data.map((room) => (
            <article className="role-list-item" key={room.id}>
              <div><strong>{room.code} · {room.name}</strong><p>{room.buildingName} · {room.capacity} places · {room.type}</p></div>
              <span className={`status-pill status-${room.status.toLowerCase()}`}>{room.status}</span>
            </article>
          ))}</div> : roomsQuery.isLoading ? <p className="role-muted">Chargement des salles…</p> : <p className="role-muted">Aucune salle enregistrée.</p>}
      </section>
    </div>
  )
}

export function NotificationsPage() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [actionError, setActionError] = useState('')
  const notificationsQuery = useQuery({
    queryKey: ['notifications', user?.id],
    queryFn: async () => (await apiRequest<ApiPage<Notification>>('/notifications?page=0&size=100')).content,
  })
  const markRead = useMutation({
    mutationFn: (id: string) => apiRequest(`/notifications/${id}/read`, { method: 'PATCH' }),
    onSuccess: () => {
      setActionError('')
      return queryClient.invalidateQueries({ queryKey: ['notifications'] })
    },
    onError: (error) => setActionError(messageFor(error)),
  })

  return (
    <div className="role-page">
      <section className="page-intro"><div><span className="eyebrow">INFORMATIONS DU CAMPUS</span><h1>Notifications</h1><p>Retrouvez les dernières informations qui vous sont destinées.</p></div></section>
      <section className="role-panel">
        {actionError && <p className="form-error" role="alert">{actionError}</p>}
        {notificationsQuery.isLoading ? <p className="role-muted">Chargement des notifications…</p>
          : notificationsQuery.isError ? <p className="inline-error">Impossible de charger les notifications.</p>
            : notificationsQuery.data?.length ? <div className="role-list">{notificationsQuery.data.map((notification) => (
              <article className={`role-list-item notification-item${notification.read ? '' : ' notification-unread'}`} key={notification.id}>
                <div><small>{formatDateTime(notification.createdAt)} · {notification.type}</small><strong>{notification.title}</strong><p>{notification.message}</p></div>
                {!notification.read && <button className="button button-secondary button-small" onClick={() => markRead.mutate(notification.id)}>Marquer comme lue</button>}
              </article>
            ))}</div> : <p className="role-muted">Vous n’avez aucune notification.</p>}
      </section>
    </div>
  )
}

export function EventCreateForm({ onCreated }: { onCreated: () => void }) {
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [location, setLocation] = useState('')
  const [startsAt, setStartsAt] = useState('')
  const [endsAt, setEndsAt] = useState('')
  const [capacity, setCapacity] = useState('30')
  const [error, setError] = useState('')
  const createEvent = useMutation({
    mutationFn: () => apiRequest('/events', {
      method: 'POST',
      body: JSON.stringify({
        title: title.trim(),
        description: description.trim(),
        location: location.trim(),
        startsAt: new Date(startsAt).toISOString(),
        endsAt: new Date(endsAt).toISOString(),
        capacity: Number(capacity),
      }),
    }),
    onSuccess: () => {
      setTitle('')
      setDescription('')
      setLocation('')
      setError('')
      onCreated()
    },
    onError: (requestError) => setError(messageFor(requestError)),
  })

  function submitEvent(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    if (!startsAt || !endsAt || Date.parse(endsAt) <= Date.parse(startsAt)) {
      setError('La fin doit être postérieure au début.')
      return
    }
    createEvent.mutate()
  }

  return (
    <section className="role-panel">
      <h2>Proposer un événement</h2>
      <p className="role-muted">Les événements créés restent en brouillon jusqu’à leur publication par l’administration.</p>
      <form className="role-form event-create-form" onSubmit={submitEvent}>
        <label className="field"><span>Titre</span><input value={title} onChange={(event) => setTitle(event.target.value)} maxLength={160} required /></label>
        <label className="field"><span>Lieu</span><input value={location} onChange={(event) => setLocation(event.target.value)} maxLength={200} required /></label>
        <label className="field"><span>Capacité</span><input type="number" value={capacity} onChange={(event) => setCapacity(event.target.value)} min={1} max={10000} required /></label>
        <label className="field"><span>Début</span><input type="datetime-local" value={startsAt} onChange={(event) => setStartsAt(event.target.value)} required /></label>
        <label className="field"><span>Fin</span><input type="datetime-local" value={endsAt} onChange={(event) => setEndsAt(event.target.value)} required /></label>
        <label className="field event-description-field"><span>Description</span><textarea value={description} onChange={(event) => setDescription(event.target.value)} maxLength={4000} rows={3} required /></label>
        {error && <p className="form-error role-form-error" role="alert">{error}</p>}
        <button className="button button-primary button-small" disabled={createEvent.isPending}>{createEvent.isPending ? 'Envoi…' : 'Créer le brouillon'}</button>
      </form>
    </section>
  )
}

function messageFor(error: unknown) {
  return error instanceof ApiError ? error.message : 'Une erreur est survenue. Réessayez.'
}

function roleName(role: ManagedUser['role']) {
  if (role === 'ETUDIANT') return 'Étudiant'
  if (role === 'ENSEIGNANT') return 'Enseignant'
  return 'Administration'
}

function formatDateTime(value: string) {
  return new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}
