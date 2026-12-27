import { createContext } from 'react'

export interface CampusUser {
  id: string
  email: string
  fullName: string
  role: 'ETUDIANT' | 'ENSEIGNANT' | 'ADMIN' | string
}

export interface AuthContextValue {
  user: CampusUser | null
  isLoading: boolean
  signIn: (email: string, password: string) => Promise<void>
  signUp: (fullName: string, email: string, password: string) => Promise<void>
  signOut: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
