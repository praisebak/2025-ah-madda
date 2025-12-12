import { css } from '@emotion/react';
import { useQuery } from '@tanstack/react-query';

import { mailDeadLetterQueryOptions } from '@/api/queries/mailDeadLetter';
import { useDeleteMailDeadLetter } from '@/api/mutations/useDeleteMailDeadLetter';
import { useRetryMailDeadLetter } from '@/api/mutations/useRetryMailDeadLetter';
import { Button } from '@/shared/components/Button';
import { Card } from '@/shared/components/Card';
import { Flex } from '@/shared/components/Flex';
import { Loading } from '@/shared/components/Loading';
import { Modal } from '@/shared/components/Modal';
import { Spacing } from '@/shared/components/Spacing';
import { Text } from '@/shared/components/Text';
import { theme } from '@/shared/styles/theme';
import { DeadLetterStatus } from '@/api/types/mailDeadLetter';

type MailDeadLetterDetailModalProps = {
  id: number;
  onClose: () => void;
};

export const MailDeadLetterDetailModal = ({ id, onClose }: MailDeadLetterDetailModalProps) => {
  const { data: deadLetter, isLoading } = useQuery(mailDeadLetterQueryOptions.detail(id));
  const deleteMutation = useDeleteMailDeadLetter();
  const retryMutation = useRetryMailDeadLetter();

  const handleDelete = async () => {
    if (window.confirm('정말 삭제하시겠습니까?')) {
      await deleteMutation.mutateAsync(id);
      onClose();
    }
  };

  const handleRetry = async () => {
    if (deadLetter?.deadLetterStatus !== DeadLetterStatus.MANUAL_WAIT) return;

    if (window.confirm('이 메일을 재전송하시겠습니까?')) {
      try {
        await retryMutation.mutateAsync(id);
        alert('메일 재전송이 요청되었습니다.');
        onClose();
      } catch (error) {
        alert('재전송 중 오류가 발생했습니다.');
      }
    }
  };

  const getStatusColor = (status: DeadLetterStatus) => {
    switch (status) {
      case DeadLetterStatus.RETRYABLE:
        return theme.colors.blue500;
      case DeadLetterStatus.MANUAL_WAIT:
        return theme.colors.orange500;
      default:
        return theme.colors.gray600;
    }
  };

  const getStatusText = (status: DeadLetterStatus) => {
    switch (status) {
      case DeadLetterStatus.RETRYABLE:
        return '자동 재시도중';
      case DeadLetterStatus.MANUAL_WAIT:
        return '수동 처리 필요';
      default:
        return status;
    }
  };

  const formatDate = (dateString: string) => {
    return new Date(dateString).toLocaleString('ko-KR', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
  };

  return (
    <Modal isOpen={true} onClose={onClose}>
      <Flex
        dir="column"
        width="100%"
        maxWidth="900px"
        padding="0"
        gap="0"
        css={css`
          max-height: 90vh;
          overflow: hidden;
          display: flex;
          flex-direction: column;
        `}
      >
        {isLoading ? (
          <Flex justifyContent="center" alignItems="center" height="400px" padding="24px">
            <Loading />
          </Flex>
        ) : deadLetter ? (
          <>
            {/* Header */}
            <Flex
              dir="column"
              padding="24px"
              gap="8px"
              css={css`
                border-bottom: 1px solid ${theme.colors.gray200};
                background-color: ${theme.colors.gray50};
              `}
            >
              <Flex justifyContent="space-between" alignItems="flex-start">
                <Flex dir="column" gap="4px">
                  <Text as="h2" type="Title" weight="bold">
                    메일 데드레터 상세
                  </Text>
                  <Text type="Body" color={theme.colors.gray600}>
                    ID: {deadLetter.id}
                  </Text>
                </Flex>
                <Flex
                  css={css`
                    display: inline-flex;
                    padding: 6px 12px;
                    border-radius: 6px;
                    background-color: ${getStatusColor(deadLetter.deadLetterStatus)}20;
                  `}
                >
                  <Text type="Label" weight="semibold" color={getStatusColor(deadLetter.deadLetterStatus)}>
                    {getStatusText(deadLetter.deadLetterStatus)}
                  </Text>
                </Flex>
              </Flex>
            </Flex>

            {/* Content - Scrollable */}
            <Flex
              dir="column"
              padding="24px"
              gap="20px"
              css={css`
                overflow-y: auto;
                flex: 1;
              `}
            >
              {/* 기본 정보 */}
              <Card
                css={css`
                  padding: 20px;
                `}
              >
                <Flex dir="column" gap="16px">
                  <Text type="Heading" weight="semibold">
                    기본 정보
                  </Text>
                  <Flex dir="column" gap="12px">
                    <DetailRow label="제목" value={deadLetter.subject} />
                    <DetailRow label="메시지 ID" value={deadLetter.messageId} />
                    <DetailRow label="Send ID" value={String(deadLetter.sendId)} />
                    <DetailRow label="재시도 횟수" value={String(deadLetter.retryCount)} />
                    <DetailRow label="생성일시" value={formatDate(deadLetter.createdAt)} />
                    <DetailRow label="수정일시" value={formatDate(deadLetter.updatedAt)} />
                  </Flex>
                </Flex>
              </Card>

              {/* 예외 메시지 */}
              {deadLetter.exceptionMessage && (
                <Card
                  css={css`
                    padding: 20px;
                  `}
                >
                  <Flex dir="column" gap="12px">
                    <Text type="Heading" weight="semibold" color={theme.colors.red600}>
                      예외 메시지
                    </Text>
                    <Flex
                      css={css`
                        padding: 16px;
                        background-color: ${theme.colors.red50};
                        border-radius: 8px;
                        border: 1px solid ${theme.colors.red200};
                        max-height: 200px;
                        overflow-y: auto;
                        word-break: break-word;
                      `}
                    >
                      <Text type="Body" color={theme.colors.red700} weight="medium">
                        {deadLetter.exceptionMessage}
                      </Text>
                    </Flex>
                  </Flex>
                </Card>
              )}

              {/* 스택 트레이스 */}
              {deadLetter.stackTrace && (
                <Card
                  css={css`
                    padding: 20px;
                  `}
                >
                  <Flex dir="column" gap="12px">
                    <Text type="Heading" weight="semibold">
                      스택 트레이스
                    </Text>
                    <Flex
                      css={css`
                        padding: 16px;
                        background-color: ${theme.colors.gray900};
                        border-radius: 8px;
                        border: 1px solid ${theme.colors.gray700};
                        max-height: 300px;
                        overflow-y: auto;
                        overflow-x: auto;
                      `}
                    >
                      <pre
                        css={css`
                          margin: 0;
                          font-family: 'Monaco', 'Menlo', 'Ubuntu Mono', 'Consolas', 'source-code-pro', monospace;
                          font-size: 12px;
                          line-height: 1.6;
                          color: ${theme.colors.gray100};
                          white-space: pre-wrap;
                          word-break: break-word;
                        `}
                      >
                        {deadLetter.stackTrace}
                      </pre>
                    </Flex>
                  </Flex>
                </Card>
              )}

              {/* 메일 본문 */}
              {deadLetter.body && (
                <Card
                  css={css`
                    padding: 20px;
                  `}
                >
                  <Flex dir="column" gap="12px">
                    <Text type="Heading" weight="semibold">
                      메일 본문 미리보기
                    </Text>
                    <Flex
                      css={css`
                        padding: 0;
                        background-color: #ffffff;
                        border-radius: 8px;
                        border: 1px solid ${theme.colors.gray200};
                        max-height: 500px;
                        overflow-y: auto;
                        overflow-x: auto;
                      `}
                    >
                      <iframe
                        srcDoc={deadLetter.body}
                        css={css`
                          width: 100%;
                          min-height: 400px;
                          border: none;
                          border-radius: 8px;
                        `}
                        title="메일 본문 미리보기"
                      />
                    </Flex>
                    <Flex
                      css={css`
                        padding: 12px;
                        background-color: ${theme.colors.gray50};
                        border-radius: 8px;
                        border: 1px solid ${theme.colors.gray200};
                        max-height: 200px;
                        overflow-y: auto;
                      `}
                    >
                      <pre
                        css={css`
                          margin: 0;
                          font-family: 'Monaco', 'Menlo', 'Ubuntu Mono', 'Consolas', 'source-code-pro', monospace;
                          font-size: 11px;
                          line-height: 1.5;
                          color: ${theme.colors.gray700};
                          white-space: pre-wrap;
                          word-break: break-word;
                        `}
                      >
                        {deadLetter.body}
                      </pre>
                    </Flex>
                  </Flex>
                </Card>
              )}
            </Flex>

            {/* Footer */}
            <Flex
              justifyContent="flex-end"
              gap="12px"
              padding="16px 24px"
              css={css`
                border-top: 1px solid ${theme.colors.gray200};
                background-color: ${theme.colors.gray50};
              `}
            >
              <Button color="secondary" onClick={onClose}>
                닫기
              </Button>
              {deadLetter.deadLetterStatus === DeadLetterStatus.MANUAL_WAIT && (
                <Button
                  color="primary"
                  onClick={handleRetry}
                  disabled={retryMutation.isPending}
                >
                  {retryMutation.isPending ? '재전송 중...' : '재전송'}
                </Button>
              )}
              <Button
                color="primary"
                onClick={handleDelete}
                disabled={deleteMutation.isPending}
              >
                {deleteMutation.isPending ? '삭제 중...' : '삭제'}
              </Button>
            </Flex>
          </>
        ) : (
          <Flex justifyContent="center" alignItems="center" height="400px" padding="24px">
            <Text type="Heading" weight="semibold" color={theme.colors.gray600}>
              데이터를 불러올 수 없습니다.
            </Text>
          </Flex>
        )}
      </Flex>
    </Modal>
  );
};

type DetailRowProps = {
  label: string;
  value: string | React.ReactNode;
};

const DetailRow = ({ label, value }: DetailRowProps) => {
  return (
    <Flex
      dir="row"
      justifyContent="space-between"
      alignItems="flex-start"
      gap="16px"
      css={css`
        padding: 12px 0;
        border-bottom: 1px solid ${theme.colors.gray100};
        
        &:last-child {
          border-bottom: none;
        }
      `}
    >
      <Flex
        css={css`
          min-width: 120px;
          flex-shrink: 0;
        `}
      >
        <Text type="Label" weight="semibold" color={theme.colors.gray600}>
          {label}
        </Text>
      </Flex>
      <Flex
        css={css`
          flex: 1;
          word-break: break-word;
        `}
      >
        {typeof value === 'string' ? (
          <Text type="Body" color={theme.colors.gray900}>
            {value}
          </Text>
        ) : (
          value
        )}
      </Flex>
    </Flex>
  );
};

