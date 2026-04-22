# 멀티 에이전트 오케스트레이터 설계 및 인터페이스 스펙

> 작성일: 2026-04-15

---

## 1. 배경 및 목표

현재 각 모듈(new-api, terminology, rag, docs, api-management 등)이 독립적인 AI 에이전트로 개발되고 있다.
각 모듈마다 별도 채팅 화면이 존재하여 사용자가 기능별로 화면을 이동해야 하는 불편함이 있다.

**목표**: 하나의 통합 채팅 화면에서 오케스트레이터가 사용자 의도를 파악하고 적절한 에이전트를 호출하여 자연스러운 대화 흐름으로 모든 기능을 처리한다.

---

## 2. 전체 구조

```
┌─────────────────────────────────────────────────────┐
│                  사용자 (통합 채팅 UI)                 │
└─────────────────────────────────────────────────────┘
                          │ SSE 스트리밍
                          ▼
┌─────────────────────────────────────────────────────┐
│              Orchestrator 에이전트                    │
│                                                     │
│  - 사용자 의도 파악                                   │
│  - 대화 히스토리 및 Context 관리                      │
│  - 적절한 하위 에이전트 선택 및 호출                   │
│  - 결과 통합 후 사용자에게 응답                        │
└─────────────────────────────────────────────────────┘
       │            │            │            │
       ▼            ▼            ▼            ▼
  new-api      terminology     rag          docs
  에이전트      에이전트        에이전트      에이전트
  (생성)       (용어검토)      (검색)       (문서생성)
                                │
                          api-management
                          에이전트
                          (수정/삭제/조회)
```

각 에이전트는 자기 도메인만 처리하고, 에이전트 간 데이터(apiId 등)는 오케스트레이터가 context로 들고 다닌다.  
백엔드 서버끼리 직접 통신할 필요 없다.

---

## 3. 실제 대화 흐름 예시

```
사용자: "사용자 조회 API 만들어줘"
  → Orchestrator → new-api 에이전트
  → "초안 생성됐습니다. 휴대전화번호 필드가 표준용어에 없어요."

사용자: "용어 검토 요청해줘"
  → Orchestrator → terminology 에이전트
  → "용어 검토 요청 완료됐습니다."

사용자: "승인됐으면 확정해줘"
  → Orchestrator → new-api 에이전트 (확정 처리)
  → "명세 확정 완료됐습니다."

사용자: "경로 /api/users로 바꿔줘"
  → Orchestrator → api-management 에이전트
  → "경로 수정 완료됐습니다."

사용자: "엑셀로 뽑아줘"
  → Orchestrator → docs 에이전트
  → "엑셀 파일 생성됐습니다."
```

사용자는 하나의 채팅창에서 끊김 없이 전체 프로세스를 처리한다.

---

## 4. sessionId 설계

sessionId는 단순한 식별자가 아니라 레벨별로 역할이 다르다.

### Level 1: 에이전트 내부 세션

```
에이전트 내부에서만 유효한 멀티턴 대화 상태 유지.
도메인 선택처럼 사용자 입력이 여러 번 필요한 경우 사용.

[오케스트레이터] → [terminology 에이전트]
                    sessionId: "orch-abc"
                    status: NEED_INPUT
                    question: "도메인을 선택해주세요"
                        ↓
[오케스트레이터] → [terminology 에이전트]
                    sessionId: "orch-abc" (이어서)
                    message: "행정으로 해줘"
                    status: COMPLETED
```

- 관리 주체: 각 에이전트
- 소멸 시점: 에이전트 처리 완료 시

---

### Level 2: 오케스트레이터 세션

```
하나의 대화 흐름 전체를 추적.
여러 에이전트를 거쳐도 같은 세션으로 묶임.
에이전트 간 context 공유의 기준점.

sessionId: "orch-xyz"
  → new-api 에이전트 호출     → apiId: "uuid-001" 생성 후 context에 저장
  → terminology 에이전트 호출 → context에서 apiId: "uuid-001" 전달
  → api-management 호출       → context에서 apiId: "uuid-001" 전달
  → docs 에이전트 호출        → context에서 apiId: "uuid-001" 전달
```

- 관리 주체: 오케스트레이터
- 소멸 시점: 대화 종료 시 (브라우저 닫기, 명시적 종료 등)

---

### Level 3: 사용자 이력 세션 (영구)

```
사용자가 다음날 돌아와도 이전 대화를 이어서 시작할 수 있게 함.

"어제 만들던 사용자 조회 API 이어서 작업해줘"
  → remote-chat DB에서 sessionId로 이력 조회
  → 오케스트레이터가 context 복원
  → 이전 작업 이어서 진행
```

- 관리 주체: remote-chat (DB 영구 저장)
- 소멸 시점: 사용자가 직접 삭제 시

---

### sessionId 흐름 구조

```
오케스트레이터 (Level 2 sessionId 발급)
      │
      ├── remote-chat에 저장 요청 (Level 3으로 영구 보관)
      │
      ├── new-api 에이전트 호출 시 sessionId 포함
      ├── terminology 에이전트 호출 시 sessionId 포함
      └── ...

각 에이전트는 내부적으로 Level 1 멀티턴 상태를 별도 관리
→ NEED_INPUT 응답 시 동일 sessionId 포함하여 반환
→ 오케스트레이터가 재호출 시 동일 sessionId로 전달
```

---

### remote-chat 팀에 필요한 API

```
1. 메시지 저장
   POST /api/chat/history
   { sessionId, role, content, agentName, context }

2. 세션 이력 조회
   POST /api/chat/history/list
   { sessionId } → 해당 세션의 전체 대화 이력

3. 사용자 세션 목록
   POST /api/chat/sessions
   { userId } → 사용자의 최근 세션 목록 (최근 채팅 화면에 표시)

4. 세션 context 조회
   POST /api/chat/sessions/context
   { sessionId } → 해당 세션의 저장된 context (apiId 등 복원용)
```

---

## 5. Orchestrator 설계

### 5-1. 위치

```
후보 1: host 패키지 (port 9990) — 현재 쉘 애플리케이션 역할, 자연스러운 위치
후보 2: remote-chat 패키지 (port 9997) — 채팅 이력 관리 역할과 시너지
후보 3: 신규 패키지 (remote-orchestrator)
```

추천: **host 패키지** — 이미 모든 Remote를 로드하는 쉘 역할이므로 통합 채팅도 여기서 담당하는 것이 자연스럽다.
단, **remote-chat이 sessionId 발급 및 이력 저장을 담당**하는 구조로 역할을 분리하는 것이 좋다.

### 5-2. 핵심 역할

**의도 파악 및 라우팅**
```
사용자 메시지 + 대화 히스토리
  → LLM이 어느 에이전트를 호출할지 판단
  → 해당 에이전트를 @Tool로 등록하여 자동 선택
```

**Context 관리**
```
에이전트 간 공유가 필요한 정보를 히스토리에 보관
예) new-api 에이전트가 생성한 apiId
    → terminology 에이전트 호출 시 context로 전달
    → api-management 에이전트 수정 시에도 동일 apiId 사용
```

**NEED_INPUT 처리**
```
하위 에이전트가 사용자 입력이 필요한 경우
  → NEED_INPUT 상태 반환
  → Orchestrator가 사용자에게 질문 전달
  → 사용자 답변을 동일 sessionId와 함께 해당 에이전트로 재전송
```

**채팅 이력 저장**
```
매 메시지마다 remote-chat에 저장 요청
  → 사용자가 나중에 돌아왔을 때 이전 대화 복원 가능
  → "어제 만들던 API 이어서 작업해줘" 처리 가능
```

### 5-3. 구현 방식 (Spring AI 기준)

```java
// 각 에이전트를 @Tool로 등록
@Tool(description = "API 명세 초안을 생성합니다. 사용자가 새 API 설계를 요청할 때 호출.")
public String callNewApiAgent(String message, String sessionId)

@Tool(description = "표준용어 검토 및 신청을 처리합니다.")
public String callTerminologyAgent(String message, String sessionId)

@Tool(description = "저장된 API 명세를 조회, 수정, 삭제합니다.")
public String callApiManagementAgent(String message, String sessionId)

@Tool(description = "유사한 API를 벡터 검색합니다.")
public String callRagAgent(String message, String sessionId)

@Tool(description = "확정된 명세를 엑셀 문서로 생성합니다.")
public String callDocsAgent(String message, String sessionId)
```

LLM이 대화 흐름을 보고 알아서 어느 @Tool을 호출할지 판단한다.

### 5-4. 시스템 프롬프트 예시

```
당신은 AI 기반 API 관리 시스템의 오케스트레이터입니다.
사용자의 요청을 분석하여 적절한 에이전트를 호출하고 결과를 통합합니다.

## 사용 가능한 에이전트

1. new-api 에이전트
   - 담당: AI 대화로 API 명세 초안 생성
   - 호출 시점: 사용자가 새 API 설계, 생성, 초안 작성을 요청할 때
   - 예시: "사용자 조회 API 만들어줘", "로그인 API 설계해줘"

2. terminology 에이전트
   - 담당: 표준용어 검색, 용어 신청, 검토 요청 처리
   - 호출 시점: 용어 관련 작업 또는 new-api 에이전트가 requiresReview=true 반환 시
   - 예시: "용어 검토 요청해줘", "이 필드명 표준용어 있어?"

3. api-management 에이전트
   - 담당: 확정된 API 명세 조회, 수정, 삭제
   - 호출 시점: 저장된 명세를 조회하거나 수정 요청 시
   - 예시: "저장된 API 목록 보여줘", "사용자 정보 조회 API에서 userId 필드 삭제해줘"

4. rag 에이전트
   - 담당: 유사 API 벡터 검색
   - 호출 시점: 유사하거나 중복된 API 혹은 용어 검색 요청 시, 
   - 예시: "비슷한 API 있어?", "이미 만들어진 조회 API 찾아줘"

5. docs 에이전트
   - 담당: 확정된 명세를 엑셀 문서로 생성
   - 호출 시점: 문서 출력, 엑셀 생성 요청 시
   - 예시: "엑셀로 뽑아줘", "swagger 문서로 생성해줘"

6. mcp 에이전트
   - 담당: MCP 서버 툴 관리
   - 호출 시점: 외부 도구 연결, MCP 관련 설정 요청 시(연결/ 제거)

## 처리 원칙

1. 사용자 요청에서 의도를 파악하여 가장 적합한 에이전트 하나를 선택한다.
2. 이전 에이전트가 반환한 result를 context에 보관하고, 다음 에이전트 호출 시 전달한다.
3. 에이전트가 NEED_INPUT을 반환하면 question을 사용자에게 그대로 전달하고,
   사용자 답변을 동일 sessionId로 해당 에이전트에 재전송한다.
4. 에이전트가 PENDING을 반환하면 "처리 중입니다. 완료되면 알려드릴게요."라고 안내한다.
5. 불필요한 에이전트를 중복 호출하지 않는다.
6. 사용자에게는 에이전트 내부 동작을 노출하지 않고 자연스러운 대화체로 응답한다.

## context 관리

- new-api 에이전트가 apiId를 반환하면 반드시 context에 저장한다.
- 이후 terminology, docs, api-management 호출 시 context.apiId를 함께 전달한다.
- 사용자가 "그거", "해당 API", "방금 만든 거"처럼 지칭할 때 context.apiId를 참조한다.
```

---

## 6. 에이전트 공통 인터페이스 스펙

모든 에이전트가 아래 포맷을 준수해야 오케스트레이터와 연동이 가능하다.

### 6-1. 필수 엔드포인트

각 팀은 아래 두 엔드포인트를 반드시 구현해야 한다.

```
POST /api/{모듈명}/agent/chat          # 동기 응답
POST /api/{모듈명}/agent/chat/stream   # SSE 스트리밍 (권장)
```

**모듈명 기준**

| 모듈 | 경로 prefix | 백엔드 포트 |
|------|------------|------------|
| new-api | `/api/new-api/agent` | 19996 |
| api-management | `/api/api/agent` | 19991 |
| terminology | `/api/terminology/agent` | 19994 |
| rag | `/api/rag/agent` | 19992 |
| mcp | `/api/mcp/agent` | 19993 |
| docs | `/api/docs/agent` | 19995 |
| chat | `/api/chat/agent` | 19997 |

> 기존 독립 채팅 엔드포인트(`/chat`, `/chat/stream`)는 유지한다. `/agent/chat`은 추가 엔드포인트다.

---

### 6-2. Request 포맷

```json
{
  "sessionId": "orch-550e8400-e29b-41d4-a716",
  "message": "사용자가 입력한 자연어 메시지",
  "context": {
    "apiId": "uuid-001"
  }
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `sessionId` | string | Y | 오케스트레이터가 발급한 세션 ID. 에이전트 내부 멀티턴 상태 유지에 사용 |
| `message` | string | Y | 사용자 자연어 요청 또는 NEED_INPUT에 대한 답변 |
| `context` | object | N | 오케스트레이터가 전달하는 이전 단계 결과 |

---

### 6-3. Response 포맷

```json
{
  "sessionId": "orch-550e8400-e29b-41d4-a716",
  "status": "COMPLETED",
  "message": "사용자에게 보여줄 텍스트 응답",
  "result": {
    "apiId": "uuid-001",
    "requiresReview": true
  },
  "question": null
}
```

| 필드 | 타입 | 필수 | 설명 |
|------|------|------|------|
| `sessionId` | string | Y | 요청에서 받은 sessionId 그대로 반환 |
| `status` | string | Y | `COMPLETED` / `PENDING` / `NEED_INPUT` |
| `message` | string | Y | 사용자에게 표시할 자연어 응답 |
| `result` | object | N | 구조화된 처리 결과. 다음 에이전트의 context로 전달됨 |
| `question` | string | N | `status=NEED_INPUT`일 때 사용자에게 물어볼 내용 |

---

### 6-4. status 코드 정의

| status | 의미 | 오케스트레이터 동작 |
|--------|------|-------------------|
| `COMPLETED` | 처리 완료 | `result`를 context에 저장 후 사용자에게 `message` 전달 |
| `PENDING` | 비동기 처리 중 (예: 용어 검토 대기) | 사용자에게 대기 안내 |
| `NEED_INPUT` | 사용자 추가 입력 필요 | `question`을 사용자에게 전달, 답변 수신 후 동일 sessionId로 재호출 |

---

### 6-5. NEED_INPUT 처리 흐름

```
[오케스트레이터] → POST /api/terminology/agent/chat
                    { sessionId: "orch-xyz", message: "용어 신청해줘" }

[terminology]   → { status: "NEED_INPUT",
                    question: "1.행정 2.복지 3.교육 중 선택해주세요." }

[오케스트레이터] → 사용자에게 question 전달

[사용자]        → "행정으로 해줘"

[오케스트레이터] → POST /api/terminology/agent/chat  ← 동일 sessionId로 재호출
                    { sessionId: "orch-xyz", message: "행정으로 해줘" }

[terminology]   → { status: "COMPLETED", message: "용어 신청 완료됐습니다." }
```

에이전트 구현 요건:
- `sessionId` 기준으로 내부 대화 상태를 유지해야 한다
- 동일 `sessionId`로 재호출 시 이전 맥락을 이어서 처리해야 한다
- 처리 완료 시 내부 상태를 정리한다

---

### 6-6. SSE 스트리밍 포맷

```
data: 안녕하세요,\n\n
data: 용어 신청이\n\n
data: 완료됐습니다.\n\n
data: [DONE]{"status":"COMPLETED","result":{"termId":"uuid"}}\n\n
```

- 텍스트 청크는 `data: {텍스트}` 형식으로 스트리밍
- 마지막 이벤트는 반드시 `[DONE]` 접두어 + JSON 메타데이터
- 오케스트레이터는 `[DONE]` 이벤트에서 `status`와 `result`를 추출

---

### 6-7. result 키 이름 규약

`result`는 처리 결과에 따라 있을 수도 없을 수도 있다.
단, 에이전트 간에 동일한 데이터를 주고받을 때는 아래 키 이름을 통일해서 사용한다.
(오케스트레이터가 중간에서 매핑 코드 없이 바로 context로 전달하기 위함)

| 키 | 생성 주체 | 소비 주체 | 설명 |
|----|----------|----------|------|
| `apiId` | new-api | api-management, terminology, docs, rag | API 명세 식별자 |
| `requiresReview` | new-api | orchestrator | 용어 검토 필요 여부 |
| `termApproved` | terminology | new-api | 용어 승인 완료 여부 |
| `documentUrl` | docs | orchestrator | 생성된 엑셀 파일 URL |
| `searchResults` | rag | orchestrator, new-api | 유사 API 검색 결과 |

위 키가 필요 없는 응답이라면 `result`를 생략하거나 팀 자체 키를 자유롭게 사용하면 된다.

---

### 6-8. 구현 체크리스트 (팀별 자가 점검)

- [ ] `POST /api/{모듈}/agent/chat` 엔드포인트 구현
- [ ] `POST /api/{모듈}/agent/chat/stream` SSE 엔드포인트 구현
- [ ] Request: `sessionId`, `message`, `context` 수신 가능
- [ ] Response: `sessionId`, `status`, `message`, `result`, `question` 반환
- [ ] `sessionId` 기준 멀티턴 대화 상태 유지
- [ ] `NEED_INPUT` 시나리오 구현 (동일 sessionId 재호출 처리)
- [ ] `PENDING` 시나리오 구현 (비동기 완료 시 콜백 또는 폴링)
- [ ] SSE 스트리밍 마지막 이벤트 `[DONE]{...}` 포맷 준수
- [ ] 공통 키 이름 규약 준수 (해당되는 경우)

---

## 7. 단계별 로드맵

```
1단계 (현재 — 각자 개발)
  - 각 모듈 독립 에이전트 개발
  - 타팀 연동은 Mock으로 대체
  - 각자 채팅 UI 보유
  ★ 전팀 미팅: 에이전트 인터페이스 스펙(섹션 6) 합의
    → 지금 합의하지 않으면 3단계에서 전팀 수정 발생

2단계 (에이전트 완성 후)
  - /agent/chat 엔드포인트 구현
  - Mock 단계에서는 항상 COMPLETED 반환하는 더미 구현으로도 충분

3단계 (Orchestrator 구현)
  - host에 통합 채팅 UI 추가
  - Orchestrator 에이전트 구현 (섹션 5)
  - 각 에이전트를 @Tool로 등록
  - remote-chat 팀 세션/이력 API 연동

4단계 (실제 연동 교체)
  - Mock → 실제 에이전트 호출로 전환
  - 모듈별 독립 채팅은 유지 (직접 접근 가능하도록)
```

---

## 8. 타팀 논의 리스트

### 전체 공통

- [ ] 에이전트 채팅 엔드포인트 포맷 합의 (섹션 6 기준)
- [ ] sessionId 기반 대화 상태 관리 지원 여부
- [ ] NEED_INPUT 처리 방식 합의
- [ ] SSE 스트리밍 지원 여부 및 `[DONE]` 포맷 준수
- [ ] Orchestrator 위치 및 담당팀 결정 (host vs remote-chat vs 신규)
- [ ] result 키 이름 규약 추가/수정 합의
- [ ] 각 에이전트의 담당 도메인 경계 명확화

---

### host 팀 (port 9990) — 대시보드 / 쉘

- [ ] Orchestrator를 host에서 담당할지 여부 결정
- [ ] 통합 채팅 UI를 host에 추가할 경우 사이드바 메뉴 구조 변경 협의
- [ ] 각 Remote 모듈의 독립 채팅은 유지할지 여부

---

### remote-api 팀 (port 9991) — API 관리

- [ ] CONFIRMED 명세 수신 방식 확정
      (new-api가 CONFIRMED 처리 후 알림을 줄지 vs 주기적으로 폴링할지)
- [ ] 에이전트 채팅 엔드포인트 제공 가능 여부
      ("저장된 API 목록 보여줘", "이 API 수정해줘" 자연어 처리)
- [ ] CONFIRMED 이후 소유권이 remote-api로 넘어가는 시점 명확화

---

### remote-rag 팀 (port 9992) — RAG 관리

- [ ] 벡터 유사도 검색 API 스펙 확정
      `POST /api/rag/search { query, top } → { results: [{ apiId, similarity, apiNm }] }`
- [ ] 에이전트 채팅 엔드포인트 제공 가능 여부
- [ ] 벡터 인덱싱 트리거 방식
      (명세 CONFIRMED 시 자동 인덱싱 vs 수동 요청)
- [ ] 인덱싱 대상 데이터 범위 (api_spec만 vs api_field 포함)

---

### remote-mcp 팀 (port 9993) — MCP 관리

- [ ] MCP 서버에서 관리하는 툴 목록 공유
      (Orchestrator가 활용 가능한 MCP 툴 파악 필요)
- [ ] MCP 서버가 Orchestrator와 연동되는 방식
      (Orchestrator가 MCP 툴을 직접 호출 vs MCP 에이전트를 통해 호출)
- [ ] 에이전트 채팅 엔드포인트 제공 가능 여부
- [ ] Orchestrator에 MCP 툴을 노출하는 방식
      (MCP 프로토콜 기반 직접 연결 vs REST API 래핑)

---

### remote-terminology 팀 (port 9994) — 표준용어 관리

- [ ] 에이전트 채팅 엔드포인트 제공 가능 여부
- [ ] sessionId 기반 멀티턴 지원 여부
      (도메인 선택 등 중간 사용자 입력이 필요한 경우)
- [ ] 승인 콜백 시 approvedFields 포함 가능 여부
      현재: `{ apiId }`
      요청: `{ apiId, approvedFields: [{ fieldId, termNm, termSource }] }`
- [ ] 용어 검토 승인 후 콜백 타이밍 (즉시 vs 배치)

---

### remote-docs 팀 (port 9995) — 문서생성

- [ ] 엑셀 생성 요청 포맷 확정
      (folder_path 기준 시트 구분 방식 확인)
- [ ] 에이전트 채팅 엔드포인트 제공 가능 여부
- [ ] 생성된 문서 전달 방식 (파일 다운로드 URL)
- [ ] 생성 대상 명세 범위 (단건 vs 폴더 경로 기준 일괄 생성)

---

### remote-chat 팀 (port 9997) — 최근 채팅

- [ ] Orchestrator를 remote-chat에서 담당할지 여부 결정
- [ ] 섹션 4의 채팅 히스토리 API 4개 제공 가능 여부
      (`/api/chat/history`, `/api/chat/history/list`, `/api/chat/sessions`, `/api/chat/sessions/context`)
- [ ] 히스토리 저장 단위 (메시지 단위 vs 세션 단위)
- [ ] sessionId 발급 주체 (remote-chat vs Orchestrator)
- [ ] 최근 채팅에서 특정 대화로 이동 시 에이전트 컨텍스트 복원 방식

---

## 9. 핵심 메시지

지금 각 팀이 개별 API 스펙을 맞추는 것보다,
오케스트레이터 통합을 전제로 **에이전트 채팅 엔드포인트 포맷(섹션 6)을 먼저 통일**하는 것이 전체 공수를 줄이는 길이다.

가장 먼저 해야 할 일은 **전체 팀이 모여 섹션 6의 인터페이스 스펙을 합의**하는 것이다.  
Mock 단계에서는 `/agent/chat`이 항상 `COMPLETED`를 반환하는 더미 구현만으로 충분하다.
