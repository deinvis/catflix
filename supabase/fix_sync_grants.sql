-- Catflix: permissões necessárias para sincronizar séries dropadas e capas/banners personalizados.
-- Execute este script uma vez no Supabase Dashboard -> SQL Editor (com a chave service_role / dono do projeto).
-- Sem estes GRANTs, o app recebe HTTP 403 (42501: permission denied for table) e os dados
-- ficam apenas locais em cada aparelho.

GRANT SELECT, INSERT, UPDATE, DELETE ON public.dropped_media TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.user_media_art TO authenticated;

-- Mantém o isolamento por usuário (RLS), como nas demais tabelas de sincronização.
ALTER TABLE public.dropped_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_media_art ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users manage own dropped media" ON public.dropped_media;
CREATE POLICY "Users manage own dropped media" ON public.dropped_media
  FOR ALL TO authenticated
  USING (user_id = auth.uid())
  WITH CHECK (user_id = auth.uid());

DROP POLICY IF EXISTS "Users manage own media art" ON public.user_media_art;
CREATE POLICY "Users manage own media art" ON public.user_media_art
  FOR ALL TO authenticated
  USING (user_id = auth.uid())
  WITH CHECK (user_id = auth.uid());
