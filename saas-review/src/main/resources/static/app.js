// Plain JavaScript, no build step. Text from the server is only ever set as text, never as HTML.
const view = document.getElementById('view');
const message = document.getElementById('message');

function element(tag, text, attributes = {}) {
  const node = document.createElement(tag);
  if (text !== null && text !== undefined) node.textContent = text;
  Object.entries(attributes).forEach(([name, value]) => node.setAttribute(name, value));
  return node;
}

async function api(path, options = {}) {
  const token = sessionStorage.getItem('token');
  const headers = { ...options.headers };
  if (token) headers.Authorization = 'Bearer ' + token;
  const response = await fetch(path, { ...options, headers });
  const body = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(body?.detail || 'Request failed (' + response.status + ')');
  }
  return body;
}

async function showServices() {
  const services = await api('/services');
  view.replaceChildren();
  for (const service of services) {
    view.append(element('h2', service.name));
    const list = element('ul');
    for (const plan of service.plans) {
      const item = element('li');
      item.append(element('a', plan.name, { href: '#plan/' + plan.id }));
      list.append(item);
    }
    view.append(list);
  }
}

async function showPlan(id) {
  const [plan, reviews] = await Promise.all([
    api('/plans/' + id),
    api('/plans/' + id + '/reviews'),
  ]);
  const score = plan.score === null ? 'No reviews yet' : plan.score + ' out of 5';
  view.replaceChildren(
    element('h2', plan.service + ' ' + plan.name),
    element('p', score + ' (' + plan.reviewCount + ' reviews)'),
  );
  for (const average of plan.attributeAverages) {
    view.append(element('p', average.name.replaceAll('_', ' ') + ': ' + average.average));
  }
  for (const review of reviews) {
    const article = element('article');
    article.append(
      element('strong', review.rating + ' / 5'),
      element('p', review.comment),
      element('small', review.proof + ', ' + review.postedOn),
    );
    view.append(article);
  }
}

async function route() {
  message.textContent = '';
  const [page, id] = location.hash.slice(1).split('/');
  try {
    if (page === 'plan') await showPlan(id);
    else await showServices();
  } catch (error) {
    message.textContent = error.message;
  }
}

window.addEventListener('hashchange', route);
route();
