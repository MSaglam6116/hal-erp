export type ImportType='CUSTOMER'|'PRODUCER'|'PRODUCT'|'CUSTOMER_OPENING_BALANCE'|'PRODUCER_OPENING_BALANCE'|'OPENING_INVENTORY'
export type ImportStatus='UPLOADED'|'VALIDATED'|'READY'|'IMPORTING'|'COMPLETED'|'FAILED'|'CANCELLED'
export type RowResult='VALID'|'INVALID'|'DUPLICATE'|'MATCHED_EXISTING'|'IMPORTED'|'SKIPPED'|'FAILED'
export type ImportDecision='CREATE_NEW'|'MATCH_EXISTING'|'SKIP'
export interface ImportBatch{id:string;importType:ImportType;originalFilename:string;status:ImportStatus;adoptionDate:string|null;totalRowCount:number;validRowCount:number;invalidRowCount:number;importedRowCount:number;skippedRowCount:number;failureMessage:string|null}
export interface ImportRow{id:string;rowNumber:number;normalizedData:Record<string,string>;result:RowResult;decision:ImportDecision|null;matchedEntityId:string|null;importedEntityId:string|null;message:string|null}
export interface Page<T>{content:T[];page:number;size:number;totalElements:number;totalPages:number;first:boolean;last:boolean}
export interface Reconciliation{imports:Record<ImportType,{imported:number;matched:number;skipped:number;invalid:number}>;customerOpeningBalanceTotal:number;producerOpeningBalanceTotal:number;openingInventory:{unit:string;totalQuantity:number;knownCostQuantity:number;unknownCostQuantity:number}[];treasuryNote:string}
