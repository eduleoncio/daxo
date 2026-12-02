<script setup>
import { onMounted, ref } from 'vue'
import api from '../services/api'

const nome = ref('')
const email = ref('')
const senha = ref('')
const confirmarSenha = ref('')
const consultores = ref([])
const carregando = ref(false)
const salvando = ref(false)
const erro = ref('')
const aviso = ref('')
const erroLista = ref('')

async function carregarConsultores() {
  carregando.value = true
  erroLista.value = ''
  try {
    const { data } = await api.get('/consultores')
    consultores.value = data
  } catch {
    erroLista.value = 'Não foi possível carregar os consultores.'
  } finally {
    carregando.value = false
  }
}

async function cadastrar() {
  erro.value = ''
  aviso.value = ''

  if (!/^(?=.*[A-Za-z])(?=.*\d).{8,72}$/.test(senha.value)) {
    erro.value = 'A senha deve ter de 8 a 72 caracteres, com letra e número.'
    return
  }
  if (senha.value !== confirmarSenha.value) {
    erro.value = 'As senhas não coincidem.'
    return
  }

  salvando.value = true
  try {
    const { data } = await api.post('/consultores', {
      nome: nome.value.trim(),
      email: email.value.trim(),
      senha: senha.value
    })
    consultores.value = [...consultores.value.filter((item) => item.id !== data.id), data]
    nome.value = ''
    email.value = ''
    senha.value = ''
    confirmarSenha.value = ''
    aviso.value = 'Consultor cadastrado com sucesso.'
  } catch (error) {
    const resposta = error.response?.data
    erro.value = resposta?.mensagem === 'Dados inválidos.'
      ? Object.values(resposta.campos || {}).join(' ') || resposta.mensagem
      : resposta?.mensagem || 'Não foi possível cadastrar o consultor.'
  } finally {
    salvando.value = false
  }
}

onMounted(carregarConsultores)
</script>

<template>
  <main class="page-wrap admin-consultores-page">
    <header class="page-head">
      <div>
        <p class="page-kicker">ADMINISTRAÇÃO</p>
        <h1 class="page-title">Consultores</h1>
        <p class="page-description">Crie acessos para a equipe e confira os consultores cadastrados.</p>
      </div>
    </header>

    <div class="admin-consultores-grid">
      <section class="glass-panel admin-form-panel">
        <p class="eyebrow">NOVO ACESSO</p>
        <h2 class="section-title">Cadastrar consultor</h2>
        <form class="admin-form" @submit.prevent="cadastrar">
          <label class="form-field">Nome
            <input v-model="nome" class="form-control" autocomplete="off" maxlength="100" required placeholder="Nome do consultor" />
          </label>
          <label class="form-field">E-mail
            <input v-model="email" class="form-control" type="email" autocomplete="off" required placeholder="consultor@empresa.com" />
          </label>
          <label class="form-field">Senha inicial
            <input v-model="senha" class="form-control" type="password" autocomplete="new-password" minlength="8" maxlength="72" required placeholder="Letra e número, mínimo de 8 caracteres" />
          </label>
          <label class="form-field">Confirmar senha
            <input v-model="confirmarSenha" class="form-control" type="password" autocomplete="new-password" minlength="8" maxlength="72" required placeholder="Repita a senha" />
          </label>
          <p v-if="erro" class="admin-message admin-error" role="alert">{{ erro }}</p>
          <p v-if="aviso" class="admin-message admin-success" role="status">{{ aviso }}</p>
          <button class="btn-primary admin-submit" type="submit" :disabled="salvando">
            {{ salvando ? 'Salvando...' : 'Cadastrar consultor' }}
          </button>
        </form>
      </section>

      <section class="glass-panel admin-list-panel">
        <div class="admin-list-head">
          <div><p class="eyebrow">EQUIPE</p><h2 class="section-title">Acessos cadastrados</h2></div>
          <span class="admin-list-count">{{ consultores.length }} contas</span>
        </div>
        <p v-if="carregando" class="admin-list-state">Carregando consultores...</p>
        <p v-else-if="erroLista" class="admin-message admin-error" role="alert">{{ erroLista }} <button type="button" @click="carregarConsultores">Tentar novamente</button></p>
        <p v-else-if="!consultores.length" class="admin-list-state">Nenhum consultor cadastrado.</p>
        <ul v-else class="admin-list">
          <li v-for="consultor in consultores" :key="consultor.id">
            <span class="admin-avatar">{{ consultor.nome?.charAt(0)?.toUpperCase() || '?' }}</span>
            <div class="admin-person"><b>{{ consultor.nome }}</b><span>{{ consultor.email }}</span></div>
            <span class="admin-profile">{{ consultor.perfil === 'ADMIN' ? 'Admin' : 'Consultor' }}</span>
          </li>
        </ul>
      </section>
    </div>
  </main>
</template>

<style scoped>
.admin-consultores-grid { display: grid; grid-template-columns: minmax(0, .9fr) minmax(0, 1.1fr); gap: 16px; }
.admin-form-panel, .admin-list-panel { min-width: 0; padding: 24px; }
.admin-form-panel > .eyebrow, .admin-list-head .eyebrow { margin: 0 0 7px; }
.admin-form { display: grid; gap: 17px; margin-top: 24px; }
.admin-submit { width: 100%; margin-top: 2px; }
.admin-message { margin: 0; padding: 11px 13px; border-radius: 10px; font-size: 12px; line-height: 1.5; }
.admin-error { border: 1px solid #6a4639; background: #352722; color: #f0c1ac; }
.admin-success { border: 1px solid #3c5f46; background: #243b2b; color: #c1e4c7; }
.admin-message button { padding: 0; border: 0; background: none; color: inherit; font-weight: 700; text-decoration: underline; }
.admin-list-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding-bottom: 17px; border-bottom: 1px solid #344039; }
.admin-list-count { flex: 0 0 auto; padding: 6px 9px; border: 1px solid #3a4a3e; border-radius: 8px; color: #a8b9ab; font-size: 10px; }
.admin-list-state { margin: 22px 0 0; color: #a8b8aa; font-size: 12px; }
.admin-list { display: grid; gap: 8px; margin: 17px 0 0; padding: 0; list-style: none; }
.admin-list li { display: flex; min-width: 0; align-items: center; gap: 12px; padding: 11px; border: 1px solid #35443a; border-radius: 12px; background: #202b23; }
.admin-avatar { display: grid; width: 36px; height: 36px; flex: 0 0 auto; place-items: center; border-radius: 10px; background: #304634; color: #c9ddcb; font-size: 13px; font-weight: 700; }
.admin-person { min-width: 0; flex: 1; }
.admin-person b, .admin-person span { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.admin-person b { color: #e4ebe5; font-size: 12px; }
.admin-person span { margin-top: 4px; color: #a8b8aa; font-size: 10px; }
.admin-profile { flex: 0 0 auto; padding: 5px 7px; border-radius: 7px; background: #304936; color: #c7e0ca; font-size: 9px; font-weight: 700; }
@media (max-width: 980px) { .admin-consultores-grid { grid-template-columns: minmax(0, 1fr); } }
@media (max-width: 760px) { .admin-form-panel, .admin-list-panel { padding: 17px; }.admin-list li { gap: 8px; }.admin-list-head { align-items: flex-start; }.admin-person span { overflow-wrap: anywhere; white-space: normal; } }
</style>
