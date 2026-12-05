# 의견 손실: 첫 해석과 묶기를 분리해서 평가

실제 저장된 댓글을 재검토했다. 새 API 호출은 없고 아래 모범 해석은 수동 검토 기준이다. 외부 사실 확인 결과가 아니다.

## 원문에서 보존해야 하는 내용

### scope

> the rule checks for more than just propTypes.

규칙은 propTypes 외의 검사도 한다.

- 대상: 대상 범위 / 발화 역할: 설명
- 저장된 3.1 첫 해석: preserved
- 저장된 3.5 첫 해석: preserved

### react19

> The propTypes checks should be always automatically disabled in react 19+.

React 19 이상에서는 propTypes 검사가 항상 자동으로 비활성화되어야 한다.

- 대상: 검사 동작 / 발화 역할: 제안/규범적 입장
- 저장된 3.1 첫 해석: weakened
- 저장된 3.5 첫 해석: preserved

### optout

> I'm perfectly content to add an option that allows you to opt out of these checks in an earlier react version, if you're using a react that supports propTypes and don't wish to benefit from them.

propTypes를 지원하는 이전 React 버전을 사용하면서 해당 기능을 원하지 않는 경우, 검사에서 빠질 수 있는 옵션 추가를 받아들인다.

- 대상: 검사 동작 / 발화 역할: 조건부 옵션 추가 수용
- 저장된 3.1 첫 해석: conditions_missing
- 저장된 3.5 첫 해석: preserved

### current

> As for the recommended config, it predates me and I don't suggest people use it. The thing I recommend people do is use this plugin via the airbnb config.

recommended 설정은 작성자가 참여하기 전부터 있었으며 작성자는 그 설정 사용을 권하지 않는다. 대신 airbnb 설정을 통해 플러그인을 쓰도록 권한다.

- 대상: 설정 선택 / 발화 역할: 현재 설정에 대한 권고
- 저장된 3.1 첫 해석: provenance_missing
- 저장된 3.5 첫 해석: missing

### future

> If I ever do a semver major, the recommended config is going to either be removed entirely, or, just match the airbnb config's react config.

작성자가 향후 semver major 변경을 한다면, recommended 설정을 전부 제거하거나 airbnb의 React 설정과 일치시킬 계획이다. 둘 중 어느 쪽인지는 이 발언에서 정하지 않았다.

- 대상: 설정 변경 / 발화 역할: 조건부 향후 계획과 대안
- 저장된 3.1 첫 해석: missing
- 저장된 3.5 첫 해석: major_condition_missing

## 평가 기준 정정

이전 결과에서 그룹 제목에 모든 조건이 없다는 점을 강조했지만, 제목과 상세 해석의 역할을 구분해야 한다. 짧은 제목은 핵심 관점 차이를 담고 상세 해석은 조건·대안을 보존하면 된다. 이 사례는 제목뿐 아니라 첫 상세 해석에도 조건이나 대안이 없어서 실패다. 원문 전체 인용은 보존되어 있으나 사용자가 원문을 다시 읽어야만 빠진 조건을 알 수 있다.

질문 댓글이 반대 그룹으로 이동한 문제는 별도다. 다중 입장 배열을 추가한다고 이 오류까지 해결되는 것은 아니다. 이미 있는 연구용 다중 대상 계약의 과거 실패를 먼저 대조하고, 새 필드를 더하는 것만으로 개선했다고 주장하지 않는다.
