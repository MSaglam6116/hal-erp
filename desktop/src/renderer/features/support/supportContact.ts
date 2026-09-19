/**
 * Contact details shown on the Support page.
 * These are placeholder values for now; the platform administrator will be able to maintain them from the
 * platform settings later, at which point this module becomes a fetch instead of a constant.
 */
export interface SupportContact {
  availability: string
  phone: { number: string; note: string }
  email: { address: string; note: string }
}

export const supportContact: SupportContact = {
  availability: '7/24 hizmetinizdeyiz',
  phone: { number: '+90 242 555 01 23', note: 'Her gün, günün her saati' },
  email: { address: 'destek@halerp.example', note: 'Tıklayın, e-posta uygulamanız açılsın' }
}

export interface FaqItem { question: string; answer: string }
export interface FaqGroup { title: string; items: FaqItem[] }

export const supportFaq: FaqGroup[] = [
  { title: 'Hesap ve giriş', items: [
    { question: 'Parolamı unuttum, ne yapmalıyım?', answer: 'Organizasyon yöneticinizden Kullanıcılar sayfasında parolanızı sıfırlamasını isteyin. Yöneticiye ulaşamıyorsanız destek hattımızı arayın.' },
    { question: 'Çok fazla hatalı deneme yaptım, giriş yapamıyorum.', answer: 'Güvenlik için birkaç hatalı denemeden sonra giriş kısa süre kilitlenir. Ekrandaki geri sayım bitince yeniden deneyebilirsiniz.' },
    { question: 'Şubemi nasıl değiştiririm?', answer: 'Sağ üstteki profil simgesine tıklayın ve "Çalışma şubesi" bölümünden şubeyi seçin. Ana sayfa ve listeler seçtiğiniz şubenin verisiyle yenilenir.' }
  ] },
  { title: 'Satış', items: [
    { question: 'Satış taslağı ile tamamlanmış satış arasındaki fark nedir?', answer: 'Taslak satış stok ve cari hesabı etkilemez, düzenlenebilir. Satış tamamlandığında stok düşülür ve müşteri hesabına işlenir; sonrasında ancak ters kayıt ile düzeltilir.' },
    { question: 'Müşteriye satış yapamıyorum.', answer: 'Müşteri "Satış Bloklu" olarak işaretlenmiş olabilir. Müşteri kartındaki Risk Durumu bölümünden nedeni görebilir, yetkiliyseniz kaldırabilirsiniz.' },
    { question: 'Son satış fiyatı nereden geliyor?', answer: 'Aynı müşteriye aynı üründen tamamlanmış en son satışın birim fiyatıdır. Yalnızca öneridir, fiyat kutusuna siz karar verirsiniz.' }
  ] },
  { title: 'Mal kabul', items: [
    { question: 'Yanlış müstahsile mal kabul girdim.', answer: 'Kayıt taslaktaysa düzenleyebilir ya da iptal edebilirsiniz. Tamamlanmış kayıtlar silinmez, ters kayıt ile düzeltilir.' },
    { question: 'Komisyon ve kesintiler nasıl hesaplanıyor?', answer: 'Otomatik kurallar tarihe göre kendiliğinden uygulanır. Hamaliye gibi manuel kuralları sağ paneldeki çiplerden seçersiniz. Nihai tutar mal kabul tamamlanırken sunucuda yeniden hesaplanır.' }
  ] },
  { title: 'Stok ve cari', items: [
    { question: 'Stok miktarı neden farklı görünüyor?', answer: 'Görüntülenen stok anlıktır ve tamamlanmamış işlemleri içermez. Kesin kontrol satış tamamlanırken yapılır. Yenile simgesiyle stoğu güncelleyebilirsiniz.' },
    { question: 'Müşteri bakiyesi nasıl okunur?', answer: 'Pozitif bakiye müşterinin bize borcunu (alacak), negatif bakiye avansı gösterir. Ayrıntılar Cari sayfasındaki hesap ekstresindedir.' }
  ] }
]
