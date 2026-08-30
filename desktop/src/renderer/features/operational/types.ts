export type OperationalEntityType = 'CUSTOMER'|'PRODUCER'|'SALE'|'GOODS_RECEIPT'|'STOCK_TRANSFER'|'TREASURY_ACCOUNT'|'PRODUCT'
export type ReminderStatus = 'OPEN'|'COMPLETED'|'CANCELLED'
export type ReminderPriority = 'LOW'|'NORMAL'|'HIGH'
export interface Note { id:string;entityType:OperationalEntityType;entityId:string;title:string|null;content:string;authorId:string;authorName:string;createdAt:string;updatedAt:string;archivedAt:string|null;editable:boolean }
export interface NoteRequest {entityType:OperationalEntityType;entityId:string;title:string;content:string}
export interface Reminder {id:string;title:string;description:string|null;dueAt:string;priority:ReminderPriority;status:ReminderStatus;entityType:OperationalEntityType|null;entityId:string|null;branchId:string|null;createdByUserId:string;createdByName:string;assignedToUserId:string;assignedToName:string;createdAt:string;updatedAt:string;completedAt:string|null;cancelledAt:string|null;overdue:boolean;dueToday:boolean;editable:boolean}
export interface ReminderRequest {title:string;description:string;dueAt:string;priority:ReminderPriority;assignedToUserId:string|null;entityType:OperationalEntityType|null;entityId:string|null}
export interface Page<T>{content:T[];number:number;size:number;totalElements:number;totalPages:number;first:boolean;last:boolean}
export interface ReminderSummary {overdue:number;dueToday:number;upcoming:number;next:Reminder[]}
export interface NotificationRow {category:'CUSTOMER_WARNING'|'CUSTOMER_BLOCKED'|'OVERDUE_REMINDER';severity:'INFO'|'WARNING'|'CRITICAL';title:string;message:string;sourceType:'CUSTOMER'|'REMINDER';sourceId:string;occurredAt:string}
export interface Assignee {id:string;name:string}
