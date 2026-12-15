import api from "@/api/client";
import type { ArchiveStatus } from "@/types/archive";

export const getArchiveStatus = async (): Promise<ArchiveStatus> => {
  const { data } = await api.get("/archive/status");
  if (data.code !== 200 || !data.data) throw new Error(data.message || "存档状态加载失败");
  return data.data;
};
