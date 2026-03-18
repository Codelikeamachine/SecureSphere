import React, { useState } from 'react';
// @ts-ignore
import {
  Modal,
  Table,
  Checkbox,
  Button,
  Tag,
  Space,
  Empty,
  Spin,
  Alert,
  Progress,
  Tooltip,
  Collapse,
  Badge,
} from 'antd';
// @ts-ignore
import {
  CheckOutlined,
  CloseOutlined,
  InfoCircleOutlined,
} from '@ant-design/icons';
import { CVSSScore } from './CVSSScore';

interface ScanResult {
  groupId: string;
  artifactId: string;
  version: string;
  hasVulnerability: boolean;
  vulnerabilities?: Array<{
    id: number;
    cveId: string;
    title: string;
    description: string;
    severity: string;
    cvssScore?: number;
    affectedVersions?: string[];
    safeVersions?: string[];
  }>;
}

interface PomScanModalProps {
  visible: boolean;
  loading: boolean;
  scanResults?: {
    totalDependencies: number;
    vulnerableDependencies: number;
    results: ScanResult[];
  };
  selectedCount: number;
  onSelectChange: (indices: Set<number>) => void;
  onAddSelected: () => Promise<void>;
  onClose: () => void;
}

const getSeverityColor = (severity?: string) => {
  switch (severity?.toLowerCase()) {
    case 'critical':
      return 'red';
    case 'high':
      return 'volcano';
    case 'medium':
      return 'gold';
    case 'low':
      return 'green';
    default:
      return 'default';
  }
};

export const PomScanModal: React.FC<PomScanModalProps> = ({
  visible,
  loading,
  scanResults,
  selectedCount,
  onSelectChange,
  onAddSelected,
  onClose,
}) => {
  const [addingSelected, setAddingSelected] = useState(false);
  const [selectedIndices, setSelectedIndices] = useState<Set<number>>(new Set());

  const handleSelectAll = () => {
    if (selectedIndices.size === scanResults?.results.length) {
      setSelectedIndices(new Set());
    } else {
      const newSet = new Set<number>();
      scanResults?.results.forEach((_, i) => newSet.add(i));
      setSelectedIndices(newSet);
    }
    onSelectChange(selectedIndices);
  };

  const handleToggleIndex = (index: number) => {
    const newSet = new Set(selectedIndices);
    if (newSet.has(index)) {
      newSet.delete(index);
    } else {
      newSet.add(index);
    }
    setSelectedIndices(newSet);
    onSelectChange(newSet);
  };

  const handleAddSelected = async () => {
    setAddingSelected(true);
    try {
      await onAddSelected();
      setSelectedIndices(new Set());
    } finally {
      setAddingSelected(false);
    }
  };

  const columns = [
    {
      title: (
        <Checkbox
          checked={
            selectedIndices.size === scanResults?.results.length &&
            scanResults?.results.length > 0
          }
          onChange={handleSelectAll}
        />
      ),
      key: 'select',
      width: 40,
      render: (_: any, __: any, index: number) => (
        <Checkbox
          checked={selectedIndices.has(index)}
          onChange={() => handleToggleIndex(index)}
        />
      ),
    },
    {
      title: 'Artifact',
      key: 'artifact',
      render: (_: any, record: ScanResult) => (
        <div>
          <div className="font-semibold">{record.artifactId}</div>
          <div className="text-xs text-gray-500">{record.groupId}</div>
        </div>
      ),
    },
    {
      title: 'Version',
      key: 'version',
      render: (_: any, record: ScanResult) => (
        <Tag>{record.version}</Tag>
      ),
      width: 100,
    },
    {
      title: 'Status',
      key: 'status',
      render: (_: any, record: ScanResult) => (
        record.hasVulnerability ? (
          <Badge status="error" text="Vulnerable" />
        ) : (
          <Badge status="success" text="Safe" />
        )
      ),
      width: 120,
    },
    {
      title: 'CVEs',
      key: 'cves',
      render: (_: any, record: ScanResult) => (
        record.vulnerabilities && record.vulnerabilities.length > 0 ? (
          <Collapse
            size="small"
            items={[
              {
                key: '1',
                label: `${record.vulnerabilities.length} CVE(s)`,
                children: (
                  <div className="space-y-2">
                    {record.vulnerabilities.map((cve) => (
                      <div key={cve.id} className="border-l-2 pl-2 border-blue-500">
                        <div className="font-semibold text-sm">{cve.cveId}</div>
                        <div className="text-xs text-gray-600">{cve.title}</div>
                        {cve.cvssScore && (
                          <div className="mt-1">
                            <CVSSScore score={cve.cvssScore} size="small" />
                          </div>
                        )}
                        {cve.affectedVersions && cve.affectedVersions.length > 0 && (
                          <div className="mt-1">
                            <span className="text-xs font-semibold text-red-600">Affected:</span>
                            <div className="flex flex-wrap gap-1">
                              {cve.affectedVersions.map((v, i) => (
                                <Tag key={i} color="red" className="text-xs">
                                  {v}
                                </Tag>
                              ))}
                            </div>
                          </div>
                        )}
                        {cve.safeVersions && cve.safeVersions.length > 0 && (
                          <div className="mt-1">
                            <span className="text-xs font-semibold text-green-600">Safe:</span>
                            <div className="flex flex-wrap gap-1">
                              {cve.safeVersions.map((v, i) => (
                                <Tag key={i} color="green" className="text-xs">
                                  {v}
                                </Tag>
                              ))}
                            </div>
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                ),
              },
            ]}
          />
        ) : (
          <CheckOutlined className="text-green-600" />
        )
      ),
    },
  ];

  return (
    <Modal
      title="POM Scan Results"
      open={visible}
      onCancel={onClose}
      width={1000}
      footer={[
        <Button key="close" onClick={onClose}>
          Close
        </Button>,
        <Button
          key="submit"
          type="primary"
          loading={addingSelected}
          disabled={selectedIndices.size === 0}
          onClick={handleAddSelected}
        >
          Add Selected ({selectedIndices.size})
        </Button>,
      ]}
    >
      <Spin spinning={loading}>
        {scanResults && (
          <div className="space-y-4">
            {/* Summary */}
            <Alert
              message={`Scan Complete: ${scanResults.vulnerableDependencies} out of ${scanResults.totalDependencies} dependencies have vulnerabilities`}
              type={scanResults.vulnerableDependencies > 0 ? 'warning' : 'success'}
              showIcon
              icon={
                scanResults.vulnerableDependencies > 0 ? (
                  <InfoCircleOutlined />
                ) : (
                  <CheckOutlined />
                )
              }
            />

            {/* Progress */}
            <div>
              <div className="flex justify-between text-sm mb-2">
                <span>Overall Status</span>
                <span>
                  {scanResults.totalDependencies - scanResults.vulnerableDependencies} Safe,{' '}
                  {scanResults.vulnerableDependencies} Vulnerable
                </span>
              </div>
              <Progress
                percent={
                  ((scanResults.totalDependencies - scanResults.vulnerableDependencies) /
                    scanResults.totalDependencies) *
                  100
                }
                strokeColor={{
                  '0%': '#ff4d4f',
                  '100%': '#52c41a',
                }}
              />
            </div>

            {/* Results Table */}
            <Table
              columns={columns}
              dataSource={scanResults.results}
              pagination={false}
              rowKey={(_, index) => index}
              size="small"
              scroll={{ x: 800 }}
            />

            {scanResults.results.length === 0 && <Empty />}
          </div>
        )}
      </Spin>
    </Modal>
  );
};

