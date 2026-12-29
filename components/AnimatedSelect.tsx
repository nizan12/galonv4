import React from 'react';
import { GlassSelect } from '@/components/liquid-glass/glass-select';

interface Option {
  value: string;
  label: string;
}

interface AnimatedSelectProps {
  value: string;
  onChange: (value: string) => void;
  options: Option[];
  className?: string;
  placeholder?: string;
  label?: string;
  hideLabel?: boolean;
  search?: string;
  empty?: string;
}

const AnimatedSelect: React.FC<AnimatedSelectProps> = ({
  value,
  onChange,
  options,
  className = '',
  placeholder = 'Pilih opsi...',
  label = 'Pilih',
  hideLabel = true,
  search,
  empty
}) => {
  const hasWidth = /(^|\s)!?w-/.test(className);
  return (
    <GlassSelect
      label={hideLabel ? <span className="sr-only">{label}</span> : label}
      value={value}
      onValueChange={(next) => onChange(next ?? '')}
      options={options.map((o) => ({ value: o.value, label: o.label }))}
      placeholder={placeholder}
      search={search}
      empty={empty}
      tempo="quick"
      className={`${hasWidth ? '' : 'w-full'} ${hideLabel ? 'gap-0!' : ''} ${className}`.trim()}
    />
  );
};

export default AnimatedSelect;
