import React from 'react';
// @ts-ignore
import { Progress, Tooltip, Tag } from 'antd';

interface CVSSScoreProps {
  score?: number;
  vector?: string;
  size?: 'small' | 'default' | 'large';
}

export const CVSSScore: React.FC<CVSSScoreProps> = ({ score, vector, size = 'default' }) => {
  const getScoreColor = (s: number): string => {
    if (s >= 9.0) return '#ff4d4f'; // red
    if (s >= 7.0) return '#ff7a45'; // orange
    if (s >= 4.0) return '#faad14'; // yellow
    return '#52c41a'; // green
  };

  const getSeverityLabel = (s: number): string => {
    if (s >= 9.0) return 'CRITICAL';
    if (s >= 7.0) return 'HIGH';
    if (s >= 4.0) return 'MEDIUM';
    return 'LOW';
  };

  const getSeverityColor = (s: number) => {
    if (s >= 9.0) return 'red';
    if (s >= 7.0) return 'volcano';
    if (s >= 4.0) return 'gold';
    return 'green';
  };

  if (!score && score !== 0) {
    return <Tag>N/A</Tag>;
  }

  const diameter = size === 'small' ? 60 : size === 'large' ? 100 : 80;
  const percent = (score / 10) * 100;

  return (
    <Tooltip title={`CVSS Vector: ${vector || 'N/A'}`}>
      <div className="flex items-center gap-3">
        <div style={{ width: diameter, height: diameter }}>
          <Progress
            type="circle"
            percent={percent}
            width={diameter}
            strokeColor={getScoreColor(score)}
            format={() => (
              <div className="text-center">
                <div className="text-lg font-bold">{score.toFixed(1)}</div>
                <div className="text-xs">/ 10</div>
              </div>
            )}
          />
        </div>
        <div>
          <Tag color={getSeverityColor(score)}>{getSeverityLabel(score)}</Tag>
          <div className="text-xs text-gray-500 mt-1">
            {score >= 9.0 && 'Critical Risk'}
            {score >= 7.0 && score < 9.0 && 'High Risk'}
            {score >= 4.0 && score < 7.0 && 'Medium Risk'}
            {score < 4.0 && 'Low Risk'}
          </div>
        </div>
      </div>
    </Tooltip>
  );
};

