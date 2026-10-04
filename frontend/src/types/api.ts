/** 백엔드 공통 에러 응답 형식 (backend global/error/ErrorResponse 와 짝). */
export type FieldError = { field: string; message: string }

export type ErrorResponse = { code: string; message: string; fieldErrors: FieldError[] }
