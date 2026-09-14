import { useRef } from 'react'
import { CreateSubmission } from './createSubmission'

export function useCreateSubmission(): CreateSubmission {
  const submission = useRef<CreateSubmission | null>(null)
  if (!submission.current) submission.current = new CreateSubmission()
  return submission.current
}
