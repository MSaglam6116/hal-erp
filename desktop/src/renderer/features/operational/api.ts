import { apiRequest } from '../../api/client'
import type { Assignee,Note,NoteRequest,NotificationRow,Page,Reminder,ReminderRequest,ReminderSummary } from './types'
export const operationalApi={
 notes:(type:string,id:string)=>apiRequest<Note[]>(`/api/notes?entityType=${type}&entityId=${id}`),
 createNote:(body:NoteRequest)=>apiRequest<Note>('/api/notes',{method:'POST',body:JSON.stringify(body)}),
 updateNote:(id:string,body:NoteRequest)=>apiRequest<Note>(`/api/notes/${id}`,{method:'PUT',body:JSON.stringify(body)}),
 archiveNote:(id:string)=>apiRequest<Note>(`/api/notes/${id}/archive`,{method:'POST'}),
 reminders:(query:string)=>apiRequest<Page<Reminder>>(`/api/reminders?${query}`),
 reminder:(id:string)=>apiRequest<Reminder>(`/api/reminders/${id}`),
 createReminder:(body:ReminderRequest)=>apiRequest<Reminder>('/api/reminders',{method:'POST',body:JSON.stringify(body)}),
 updateReminder:(id:string,body:ReminderRequest)=>apiRequest<Reminder>(`/api/reminders/${id}`,{method:'PUT',body:JSON.stringify(body)}),
 complete:(id:string)=>apiRequest<Reminder>(`/api/reminders/${id}/complete`,{method:'POST'}),
 cancel:(id:string)=>apiRequest<Reminder>(`/api/reminders/${id}/cancel`,{method:'POST'}),
 summary:()=>apiRequest<ReminderSummary>('/api/reminders/summary'),
 assignees:()=>apiRequest<Assignee[]>('/api/reminders/assignees'),
 notifications:(query:string)=>apiRequest<Page<NotificationRow>>(`/api/notifications/operational?${query}`)
}
