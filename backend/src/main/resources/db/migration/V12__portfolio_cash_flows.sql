-- 组合资金进出（手动记录）：正数为转入，负数为转出。只增不改，记错了删除后重记。
-- 用于把回撤改为按单位净值计算：资金进出改变份额，不算涨跌。
CREATE TABLE portfolio_cash_flows (
    id          BIGSERIAL        PRIMARY KEY,
    flow_date   DATE             NOT NULL,
    amount      DOUBLE PRECISION NOT NULL CHECK (amount <> 0),
    note        VARCHAR(200),
    created_at  TIMESTAMPTZ      NOT NULL
);
CREATE INDEX idx_portfolio_cash_flows_date ON portfolio_cash_flows (flow_date);
