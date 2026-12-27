import { useEffect, useMemo, useState, type ReactNode } from 'react'
import {
  apiRequest,
  clearTokens,
  hasSession,
  saveTokens,
  type AuthTokens,
} from '../api/client'
import { AuthContext, type CampusUser, type AuthContextValue } from './context'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CampusUser | null>(null)
  const [isLoading, setIsLoading] = useState(hasSession)

  useEffect(() => {
    let active = true
    if (!hasSession()) {
      return () => {
        active = false
      }
    }

    apiRequest<CampusUser>('/users/me')
      .then((currentUser) => {
        if (active) setUser(currentUser)
      })
      .catch(() => {
        clearTokens()
        if (active) setUser(null)
      })
      .finally(() => {
        if (active) setIsLoading(false)
      })

    return () => {
      active = false
    }
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      async signIn(email, password) {
        const tokens = await apiRequest<AuthTokens>(
          '/auth/login',
          {
            method: 'POST',
            body: JSON.stringify({ email, password }),
          },
          { authenticated: false },
        )
        saveTokens(tokens)
        const currentUser = await apiRequest<CampusUser>('/users/me')
        setUser(currentUser)
      },
      async signUp(fullName, email, password) {
        await apiRequest(
          '/auth/register',
          {
            method: 'POST',
            body: JSON.stringify({ fullName, email, password }),
          },
          { authenticated: false },
        )
        const tokens = await apiRequest<AuthTokens>(
          '/auth/login',
          {
            method: 'POST',
            body: JSON.stringify({ email, password }),
          },
          { authenticated: false },
        )
        saveTokens(tokens)
        const currentUser = await apiRequest<CampusUser>('/users/me')
        setUser(currentUser)
      },
      async signOut() {
        const refreshToken = sessionStorage.getItem('smart-campus.refresh-token')
        try {
          if (refreshToken) {
            await apiRequest(
              '/auth/logout',
              {
                method: 'POST',
                body: JSON.stringify({ refreshToken }),
              },
              { retryOnUnauthorized: false },
            )
          }
        } finally {
          clearTokens()
          setUser(null)
        }
      },
    }),
    [user, isLoading],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
